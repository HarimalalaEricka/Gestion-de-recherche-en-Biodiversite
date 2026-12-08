<script setup>
import { usePage } from '../../composables/usePage'
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { insertItem, getItems, getItemById } from '../../services/api'
import SearchSelect from '../../components/SearchSelect.vue'
import { useAccessError } from '../../composables/useAccessError'
const { gererAcces } = useAccessError()
usePage()
const route = useRoute()

const idOccurrence = Number(route.params.idOccurrence)
const idEvent = ref(0)
const idDataset = ref(0)

// Noms des endpoints : à ajuster d'après Swagger si besoin
const API = {
    analyses: 'nucleotide-analysiss',
    sequences: 'nucleotide-sequences',
    protocoles: 'molecular-protocols',
    liaisonsMateriel: 'occurrence-material-entitys',
    identifications: 'identifications'
}

const success = ref('')
const error = ref('')

/* ------------------------------------------------------------------ */
/* Occurrence courante (pour retrouver l'événement et le dataset)      */
/* ------------------------------------------------------------------ */

async function chargerOccurrence() {
    const occ = await getItemById('occurrences', idOccurrence)
    idEvent.value = occ?.event?.eventID ?? occ?.eventID ?? 0
    idDataset.value = occ?.event?.dataset?.datasetID ?? occ?.event?.datasetID ?? 0
}

/* ------------------------------------------------------------------ */
/* Libellés                                                            */
/* ------------------------------------------------------------------ */

function libelleSequence(s) {
    if (!s) return ''
    const seq = s.sequence ?? s.sequence_ ?? ''
    return seq ? (seq.length > 24 ? seq.slice(0, 24) + '…' : seq) : `Séquence #${s.nucleotideSequenceID}`
}

function libelleProtocole(p) {
    if (!p) return ''
    const texte = [p.protocol?.protocolName, p.assayType].filter(Boolean).join(' — ')
    return texte || `Protocole #${p.molecularProtocolID}`
}

function libelleEntite(m) {
    if (!m) return ''
    const code = [m.institutionCode, m.collectionCode, m.catalogNumber].filter(Boolean).join(' ')
    return code || `Matériel #${m.materialEntityID}`
}

function libelleIdentification(i) {
    if (!i) return ''
    return i.taxon?.scientificName ?? `Identification #${i.identificationID}`
}

// Libellé d'un objet imbriqué d'une ligne : d'abord via la liste chargée, sinon via l'objet lui-même
function etiquette(items, cle, obj, fabrique) {
    if (!obj) return ''
    return items.find(i => i[cle] === obj[cle])?.label || fabrique(obj)
}

// SearchSelect peut renvoyer l'objet complet ou seulement l'id : on gère les deux
function idDe(valeur, cle) {
    if (valeur === null || valeur === undefined || valeur === '') return null
    return typeof valeur === 'object' ? valeur[cle] : valeur
}

// Retrouve l'ID d'occurrence d'une ligne, quelle que soit la forme de la réponse
function occurrenceDe(l) {
    return l.occurrence?.occurrenceID ?? l.occurrenceID ?? l.id?.occurrenceID
}

/* ------------------------------------------------------------------ */
/* Listes de référence (pour le formulaire et les libellés)            */
/* ------------------------------------------------------------------ */

const sequenceItems = ref([])
const protocoleItems = ref([])
const entiteItems = ref([])
const identificationItems = ref([])

async function chargerSequences() {
    const data = await getItems(API.sequences)
    sequenceItems.value = (data.items ?? data ?? []).map(s => ({
        nucleotideSequenceID: s.nucleotideSequenceID,
        sequence: s.sequence ?? s.sequence_ ?? '',
        label: `#${s.nucleotideSequenceID} ${libelleSequence(s)}`
    }))
}

async function chargerProtocoles() {
    const data = await getItems(API.protocoles)
    protocoleItems.value = (data.items ?? data ?? []).map(p => ({
        molecularProtocolID: p.molecularProtocolID,
        label: libelleProtocole(p)
    }))
}

async function chargerEntites() {
    // Matériel lié à l'occurrence courante
    const data = await getItems(API.liaisonsMateriel, { occurrenceID: idOccurrence })
    entiteItems.value = (data.items ?? data ?? [])
        .filter(l => occurrenceDe(l) === idOccurrence)
        .map(l => l.materialEntity)
        .filter(Boolean)
        .map(m => ({
            materialEntityID: m.materialEntityID,
            label: libelleEntite(m)
        }))
}

async function chargerIdentifications() {
    // Identifications de l'occurrence courante
    const data = await getItems(API.identifications, { occurrenceID: idOccurrence })
    identificationItems.value = (data.items ?? data ?? [])
        .filter(i => occurrenceDe(i) === idOccurrence)
        .map(i => ({
            identificationID: i.identificationID,
            label: libelleIdentification(i)
        }))
}

/* ------------------------------------------------------------------ */
/* Tableau (pagination côté backend)                                   */
/* ------------------------------------------------------------------ */

const lignes = ref([])
const total = ref(0)
const loading = ref(false)
const page = ref(1)
const perPage = ref(5)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / perPage.value)))

let lignesRequestId = 0

async function chargerLignes() {
    const requestId = ++lignesRequestId
    loading.value = true

    try {
        // Analyses de l'événement de l'occurrence courante
        const { items, total: totalServeur } = await getItems(
            API.analyses,
            { 'event.eventID': idEvent.value },
            { page: page.value, perPage: perPage.value }
        )

        // Réponse d'une requête plus récente déjà en cours : on ignore celle-ci
        if (requestId !== lignesRequestId) return

        // Page devenue vide : reculer d'une page
        if (items.length === 0 && page.value > 1) {
            page.value--
            return
        }

        lignes.value = items
        total.value = totalServeur ?? 0
    }
    catch (err) {
        if (requestId !== lignesRequestId) return
        lignes.value = []
        total.value = 0
        error.value = 'Erreur lors du chargement des analyses : ' + err.message
    }
    finally {
        if (requestId === lignesRequestId) loading.value = false
    }
}

// Nouvelle taille de page : retour page 1
watch(perPage, () => {
    if (page.value !== 1) {
        page.value = 1            // le watcher de page fera le fetch
    } else {
        chargerLignes()
    }
})

watch(page, chargerLignes)

// Recharge le tableau après un ajout (page 1)
function rafraichir() {
    if (page.value !== 1) {
        page.value = 1
        return Promise.resolve()
    }
    return chargerLignes()
}

/* ------------------------------------------------------------------ */
/* Création à la volée d'une séquence                                  */
/* ------------------------------------------------------------------ */

const nouvelleSequenceOuverte = ref(false)
const nouvelleSequence = ref('')
const creationSequence = ref(false)

async function creerSequence() {
    // Nettoyage : suppression des espaces / retours à la ligne, majuscules
    const seq = nouvelleSequence.value.replace(/\s+/g, '').toUpperCase()
    if (!seq) return
    error.value = ''

    // Codes IUPAC des nucléotides (ACGTU + codes ambigus) et tiret
    if (!/^[ACGTURYSWKMBDHVN-]+$/.test(seq)) {
        error.value = "La séquence contient des caractères invalides (codes IUPAC attendus : A, C, G, T, U, N…)."
        return
    }

    creationSequence.value = true
    try {
        // La séquence est unique en base : on réutilise l'existante si elle y est déjà
        let item = sequenceItems.value.find(s => s.sequence.toUpperCase() === seq)
        if (!item) {
            const cree = await insertItem(API.sequences, { sequence: seq })
            await chargerSequences()
            item = sequenceItems.value.find(s => s.nucleotideSequenceID === cree?.nucleotideSequenceID)
                ?? sequenceItems.value.find(s => s.sequence.toUpperCase() === seq)
        }
        sequenceChoisi.value = item ?? null
        comboKey.value++                       // force SearchSelect à afficher la sélection
        nouvelleSequence.value = ''
        nouvelleSequenceOuverte.value = false
    }
    catch (err) {
        error.value = 'Erreur lors de la création de la séquence : ' + err.message
    }
    finally {
        creationSequence.value = false
    }
}

/* ------------------------------------------------------------------ */
/* Formulaire d'ajout                                                  */
/* ------------------------------------------------------------------ */

const showForm = ref(false)
const formRef = ref(null)
const saving = ref(false)
const submitted = ref(false)
const comboKey = ref(0)          // change pour vider / rafraîchir les listes de recherche

const sequenceChoisi = ref(null)
const protocoleChoisi = ref(null)
const entiteChoisi = ref(null)
const identificationChoisi = ref(null)
const nbLectures = ref('')
const totalLectures = ref('')

function ouvrirFormulaire() {
    success.value = ''
    error.value = ''
    showForm.value = true
}

function resetForm() {
    sequenceChoisi.value = null
    protocoleChoisi.value = null
    entiteChoisi.value = null
    identificationChoisi.value = null
    nbLectures.value = ''
    totalLectures.value = ''
    nouvelleSequence.value = ''
    nouvelleSequenceOuverte.value = false
    submitted.value = false
    comboKey.value++
    formRef.value?.classList.remove('was-validated')
}

function fermerFormulaire() {
    showForm.value = false
    error.value = ''
    resetForm()
}

// '' → null, sinon nombre
function enNombre(v) {
    return v === '' || v === null || v === undefined ? null : Number(v)
}

async function enregistrer() {
    success.value = ''
    error.value = ''
    submitted.value = true
    formRef.value.classList.add('was-validated')

    if (!formRef.value.checkValidity()) return

    const idSequence = idDe(sequenceChoisi.value, 'nucleotideSequenceID')
    const idProtocole = idDe(protocoleChoisi.value, 'molecularProtocolID')
    const idEntite = idDe(entiteChoisi.value, 'materialEntityID')
    const idIdentification = idDe(identificationChoisi.value, 'identificationID')

    if (!idSequence) {
        error.value = "Choisissez ou créez une « Séquence »."
        return
    }
    if (!idProtocole) {
        error.value = "Choisissez un « Protocole moléculaire » dans la liste."
        return
    }
    if (!idEntite) {
        error.value = "Choisissez une « Entité matérielle » dans la liste."
        return
    }
    if (!idEvent.value) {
        error.value = "Événement introuvable pour cette occurrence."
        return
    }

    const lectures = enNombre(nbLectures.value)
    const totalLect = enNombre(totalLectures.value)
    if (lectures !== null && totalLect !== null && lectures > totalLect) {
        error.value = "Le nombre de lectures ne peut pas dépasser le total des lectures."
        return
    }

    saving.value = true
    try {
        const corps = {
            readCount: lectures,
            totalReadCount: totalLect,
            nucleotideSequence: { nucleotideSequenceID: idSequence },
            molecularProtocol: { molecularProtocolID: idProtocole },
            materialEntity: { materialEntityID: idEntite },
            event: { eventID: idEvent.value }
        }
        // L'identification est optionnelle (colonne nullable)
        if (idIdentification) {
            corps.identification = { identificationID: idIdentification }
        }

        await insertItem(API.analyses, corps)
        success.value = 'Ligne enregistrée.'
        resetForm()
        await rafraichir()
    }
    catch (err) {
        error.value = 'Erreur lors de l\'enregistrement : ' + err.message
    }
    finally {
        saving.value = false
    }
}

onMounted(async () => {
    try {
        await chargerOccurrence()      // nécessaire pour connaître l'événement
        // Les libellés du tableau se mettent à jour dès que les listes arrivent (réactif)
        await Promise.all([
            chargerLignes(),
            chargerSequences(),
            chargerProtocoles(),
            chargerEntites(),
            chargerIdentifications()
        ])
    }
    catch (err) {
        if (gererAcces(err)) return
        error.value = 'Erreur lors du chargement : ' + err.message
    }
})
</script>

<template>
  <main id="content" class="p-4 d-grid gap-4 align-content-start">

    <nav class="page-breadcrumb breadcrumb" aria-label="Fil d'Ariane">
      <ol class="breadcrumb mb-0">
        <li class="breadcrumb-item"><router-link to="/accueil">Accueil</router-link></li>
        <li class="breadcrumb-item"><router-link to="/saisie/saisie-contexte">Saisie</router-link></li>
        <li class="breadcrumb-item"><router-link :to="`/saisie/saisie-complements/${idOccurrence}`">Saisie : compléments</router-link></li>
        <li class="breadcrumb-item active" aria-current="page">Analyse ADN</li>
      </ol>
    </nav>

    <h1 class="h3 mb-0">Nouvelle observation</h1>

    <ul class="nav nav-tabs">
      <li class="nav-item">
        <router-link class="nav-link" :to="`/saisie/saisie-contexte/${idDataset}`">1 Contexte</router-link>
      </li>
      <li class="nav-item">
        <router-link class="nav-link" :to="`/saisie/saisie-observations/${idEvent}`">2 Observations</router-link>
      </li>
      <li class="nav-item">
        <router-link class="nav-link" :to="`/saisie/saisie-identification/${idOccurrence}`">3 Identification</router-link>
      </li>
      <li class="nav-item">
        <router-link class="nav-link active" :to="`/saisie/saisie-complements/${idOccurrence}`">4 Compléments</router-link>
      </li>
    </ul>

    <div>

      <!-- Liste -->
      <div class="card">
        <div class="card-header fw-semibold">Analyses ADN de l'événement n° {{ idEvent }}</div>

        <div class="card-body d-grid gap-3">

          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th scope="col">Séquence</th>
                  <th scope="col">Protocole moléculaire</th>
                  <th scope="col">Entité matérielle</th>
                  <th scope="col">Lectures</th>
                  <th scope="col">Total lectures</th>
                  <th scope="col">Identification</th>
                </tr>
              </thead>

              <tbody>
                <tr v-if="loading">
                  <td colspan="6" class="text-center text-body-secondary">Chargement...</td>
                </tr>

                <tr v-else-if="lignes.length === 0">
                  <td colspan="6" class="text-center text-body-secondary">
                    Aucune analyse ADN pour cet événement.
                  </td>
                </tr>

                <template v-else>
                  <tr v-for="l in lignes" :key="l.nucleotideAnalysisID">
                    <td class="font-monospace">{{ etiquette(sequenceItems, 'nucleotideSequenceID', l.nucleotideSequence, libelleSequence) }}</td>
                    <td>{{ etiquette(protocoleItems, 'molecularProtocolID', l.molecularProtocol, libelleProtocole) }}</td>
                    <td>{{ etiquette(entiteItems, 'materialEntityID', l.materialEntity, libelleEntite) }}</td>
                    <td>{{ l.readCount }}</td>
                    <td>{{ l.totalReadCount }}</td>
                    <td>{{ l.identification ? etiquette(identificationItems, 'identificationID', l.identification, libelleIdentification) : '—' }}</td>
                  </tr>
                </template>
              </tbody>
            </table>
          </div>

          <!-- Pagination -->
          <div class="d-flex flex-wrap justify-content-between align-items-center gap-2">
            <small class="text-body-secondary">{{ total }} ligne(s)</small>

            <div class="d-flex align-items-center gap-2">
              <select class="form-select form-select-sm w-auto" v-model.number="perPage" aria-label="Lignes par page">
                <option :value="5">5</option>
                <option :value="10">10</option>
                <option :value="20">20</option>
              </select>

              <button type="button" class="btn btn-sm btn-outline-secondary" :disabled="page <= 1 || loading" @click="page--">
                Précédent
              </button>

              <span class="small">Page {{ page }} / {{ totalPages }}</span>

              <button type="button" class="btn btn-sm btn-outline-secondary" :disabled="page >= totalPages || loading" @click="page++">
                Suivant
              </button>
            </div>
          </div>

          <div v-if="success" class="alert alert-success mb-0" role="status">{{ success }}</div>
          <div v-if="error && !showForm" class="alert alert-danger mb-0" role="alert">{{ error }}</div>

          <div v-if="!showForm" class="d-flex flex-wrap gap-2">
            <button type="button" class="btn btn-outline-secondary" @click="ouvrirFormulaire">
              + Ajouter une analyse
            </button>
          </div>

        </div>
      </div>

      <!-- Formulaire : ajouter une ligne -->
      <div v-if="showForm" class="card">
        <div class="card-header fw-semibold">Nouvelle analyse ADN</div>

        <form
          ref="formRef"
          class="card-body d-grid gap-3 needs-validation"
          novalidate
          @submit.prevent="enregistrer"
        >

          <div class="row g-3">
            <!-- Séquence -->
            <div class="col-md">
              <label class="form-label" for="f-sequence">
                Séquence<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`sequence-${comboKey}`"
                v-model="sequenceChoisi"
                :items="sequenceItems"
                label-key="label"
                id-key="nucleotideSequenceID"
                input-id="f-sequence"
                :invalid="submitted"
              />

              <button
                v-if="!nouvelleSequenceOuverte"
                type="button"
                class="btn btn-link btn-sm px-0"
                @click="nouvelleSequenceOuverte = true"
              >
                + Nouvelle séquence
              </button>

              <div v-else class="mt-2 d-grid gap-2">
                <textarea
                  class="form-control form-control-sm font-monospace"
                  rows="3"
                  placeholder="Collez la séquence (ex. ATGCGTAC…)"
                  aria-label="Nouvelle séquence"
                  v-model="nouvelleSequence"
                ></textarea>
                <div class="d-flex gap-2">
                  <button type="button" class="btn btn-sm btn-outline-primary" :disabled="creationSequence || !nouvelleSequence.trim()" @click="creerSequence">
                    {{ creationSequence ? '...' : 'Créer' }}
                  </button>
                  <button type="button" class="btn btn-sm btn-outline-secondary" :disabled="creationSequence" @click="nouvelleSequenceOuverte = false">
                    Annuler
                  </button>
                </div>
              </div>
            </div>

            <!-- Protocole moléculaire -->
            <div class="col-md">
              <label class="form-label" for="f-protocole">
                Protocole moléculaire<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`protocole-${comboKey}`"
                v-model="protocoleChoisi"
                :items="protocoleItems"
                label-key="label"
                id-key="molecularProtocolID"
                input-id="f-protocole"
                :invalid="submitted"
              />
              <router-link
                class="btn btn-link btn-sm px-0"
                :to="`/complements/molecular-protocol/${idOccurrence}`"
              >
                Gérer les protocoles moléculaires
              </router-link>
            </div>
          </div>

          <div class="row g-3">
            <!-- Entité matérielle -->
            <div class="col-md">
              <label class="form-label" for="f-entite">
                Entité matérielle<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`entite-${comboKey}`"
                v-model="entiteChoisi"
                :items="entiteItems"
                label-key="label"
                id-key="materialEntityID"
                input-id="f-entite"
                :invalid="submitted"
              />
              <small class="text-body-secondary">Matériel lié à cette occurrence.</small>
            </div>

            <!-- Identification -->
            <div class="col-md">
              <label class="form-label" for="f-identification">Identification (optionnel)</label>
              <SearchSelect
                :key="`identification-${comboKey}`"
                v-model="identificationChoisi"
                :items="identificationItems"
                label-key="label"
                id-key="identificationID"
                input-id="f-identification"
              />
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-nbLectures">Nombre de lectures</label>
              <input id="f-nbLectures" class="form-control" type="number" min="0" step="1" v-model="nbLectures" placeholder="ex. 1520" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-totalLectures">Total des lectures</label>
              <input id="f-totalLectures" class="form-control" type="number" min="0" step="1" v-model="totalLectures" placeholder="ex. 48200" />
            </div>
          </div>

          <div v-if="error" class="alert alert-danger mb-0" role="alert">{{ error }}</div>

          <div class="d-flex flex-wrap gap-2">
            <button type="submit" class="btn btn-primary" :disabled="saving">
              {{ saving ? 'Enregistrement...' : 'Enregistrer la ligne' }}
            </button>
            <button type="button" class="btn btn-outline-secondary" :disabled="saving" @click="fermerFormulaire">
              Fermer
            </button>
          </div>

        </form>
      </div>

      <div class="d-flex flex-wrap gap-2">
        <router-link class="btn btn-outline-secondary" :to="`/saisie/saisie-complements/${idOccurrence}`">
          Précédent
        </router-link>
      </div>

    </div>

  </main>
</template>