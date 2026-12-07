<script setup>
import { usePage } from '../../composables/usePage'
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { insertItem, getItems, getItemById } from '../../services/api'
import SearchSelect from '../../components/SearchSelect.vue'

usePage()
const route = useRoute()

const idOccurrence = Number(route.params.idOccurrence)
const idEvent = ref(0)
const idDataset = ref(0)

// Noms des endpoints : à ajuster d'après Swagger si besoin
const API = {
    references: 'bibliographic-resources',
    liensEvenement: 'event-references',
    liensIdentification: 'identification-references',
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

// SearchSelect peut renvoyer l'objet complet ou seulement l'id : on gère les deux
function idDe(valeur, cle) {
    if (valeur === null || valeur === undefined || valeur === '') return null
    return typeof valeur === 'object' ? valeur[cle] : valeur
}

function tronquer(texte, max = 80) {
    if (!texte) return ''
    return texte.length > max ? texte.slice(0, max) + '…' : texte
}

/* ------------------------------------------------------------------ */
/* Listes de référence (pour le formulaire)                            */
/* ------------------------------------------------------------------ */

const referenceItems = ref([])
const referencesParId = ref({})
const identificationItems = ref([])

async function chargerReferences() {
    const data = await getItems(API.references)
    const liste = data.items ?? data ?? []
    referencesParId.value = Object.fromEntries(liste.map(r => [r.referenceID, r]))
    referenceItems.value = liste.map(r => ({
        referenceID: r.referenceID,
        referenceType: r.referenceType,
        label: `${r.referenceType ?? ''} — ${tronquer(r.reference, 70)}`.replace(/^ — /, '')
    }))
}

async function chargerIdentifications() {
    // Identifications de l'occurrence courante
    const data = await getItems(API.identifications, { occurrenceID: idOccurrence })
    identificationItems.value = (data.items ?? data ?? [])
        .filter(i => (i.occurrence?.occurrenceID ?? i.occurrenceID) === idOccurrence)
        .map(i => ({
            identificationID: i.identificationID,
            label: i.taxon?.scientificName ?? `Identification #${i.identificationID}`
        }))
}

// Types déjà utilisés : proposés en suggestion dans le champ « Type »
const typesExistants = computed(() => {
    const types = referenceItems.value.map(r => r.referenceType).filter(Boolean)
    return [...new Set(types)]
})

/* ------------------------------------------------------------------ */
/* Lecture d'un lien (clé composite : objet imbriqué ou id seul)       */
/* ------------------------------------------------------------------ */

function idIdentificationDuLien(l) {
    return idDe(l.identificationID ?? l.identification ?? l.id?.identificationID, 'identificationID')
}

function referenceDuLien(l) {
    const brut = l.referenceID ?? l.bibliographicResource ?? l.reference ?? l.id?.referenceID
    if (brut && typeof brut === 'object') return brut
    return referencesParId.value[brut] ?? null
}

/* ------------------------------------------------------------------ */
/* Tableau (pagination côté backend)                                   */
/* ------------------------------------------------------------------ */

// Source affichée : un seul endpoint à la fois, donc une pagination cohérente
const source = ref('evenement')          // 'evenement' | 'identification'

const lignes = ref([])
const total = ref(0)
const loading = ref(false)
const page = ref(1)
const perPage = ref(10)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / perPage.value)))

// Endpoint et filtres selon la cible (à ajuster si les noms de champs diffèrent)
function endpointPour(cible) {
    return cible === 'evenement' ? API.liensEvenement : API.liensIdentification
}

function filtresListe(cible) {
    return cible === 'evenement'
        ? { 'event.eventID': idEvent.value }
        : { 'identification.occurrence.occurrenceID': idOccurrence }
}

let lignesRequestId = 0

async function chargerLignes() {
    const requestId = ++lignesRequestId
    loading.value = true

    try {
        const cible = source.value
        const { items, total: totalServeur } = await getItems(
            endpointPour(cible),
            filtresListe(cible),
            { page: page.value, perPage: perPage.value }
        )

        if (requestId !== lignesRequestId) return

        // Page devenue vide : reculer d'une page
        if (items.length === 0 && page.value > 1) {
            page.value--
            return
        }

        lignes.value = items
            .map(l => {
                const r = referenceDuLien(l)
                if (!r) return null

                if (cible === 'evenement') {
                    return { cle: `ev-${r.referenceID}`, ref: r, lieA: 'Événement' }
                }

                const idIdent = idIdentificationDuLien(l)
                const nom = identificationItems.value.find(i => i.identificationID === idIdent)?.label
                return {
                    cle: `id-${idIdent}-${r.referenceID}`,
                    ref: r,
                    lieA: `Identification : ${nom ?? '#' + idIdent}`
                }
            })
            .filter(Boolean)

        total.value = totalServeur ?? 0
    }
    catch (err) {
        if (requestId !== lignesRequestId) return
        lignes.value = []
        total.value = 0
        error.value = 'Erreur lors du chargement des références : ' + err.message
    }
    finally {
        if (requestId === lignesRequestId) loading.value = false
    }
}

// Changement de source ou de taille de page : retour page 1
watch([source, perPage], () => {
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

// La référence est-elle déjà liée à cette cible ? (vérifié côté backend)
async function dejaLie(idReference, cible, idIdentification) {
    const filtres = cible === 'evenement'
        ? { 'event.eventID': idEvent.value }
        : { 'identification.identificationID': idIdentification }

    const { items } = await getItems(endpointPour(cible), filtres, { page: 1, perPage: 1000 })
    return items.some(l => referenceDuLien(l)?.referenceID === idReference)
}

/* ------------------------------------------------------------------ */
/* Formulaire d'ajout                                                  */
/* ------------------------------------------------------------------ */

const showForm = ref(false)
const formRef = ref(null)
const saving = ref(false)
const submitted = ref(false)
const comboKey = ref(0)          // change pour vider les listes de recherche

const lierA = ref('evenement')              // 'evenement' | 'identification'
const modeReference = ref('existante')      // 'existante' | 'nouvelle'

const identificationChoisie = ref(null)
const referenceChoisie = ref(null)
const nouveauType = ref('')
const nouvelleReference = ref('')
const nouvellesRemarques = ref('')

function ouvrirFormulaire() {
    success.value = ''
    error.value = ''
    showForm.value = true
}

function resetForm() {
    lierA.value = 'evenement'
    modeReference.value = 'existante'
    identificationChoisie.value = null
    referenceChoisie.value = null
    nouveauType.value = ''
    nouvelleReference.value = ''
    nouvellesRemarques.value = ''
    submitted.value = false
    comboKey.value++
    formRef.value?.classList.remove('was-validated')
}

function fermerFormulaire() {
    showForm.value = false
    error.value = ''
    resetForm()
}

async function enregistrer() {
    success.value = ''
    error.value = ''
    submitted.value = true
    formRef.value.classList.add('was-validated')

    if (!formRef.value.checkValidity()) return

    const cible = lierA.value

    // Cible du lien
    const idIdentification = cible === 'identification'
        ? idDe(identificationChoisie.value, 'identificationID')
        : null

    if (cible === 'identification' && !idIdentification) {
        error.value = "Choisissez une « Identification » dans la liste."
        return
    }
    if (cible === 'evenement' && !idEvent.value) {
        error.value = "Événement introuvable pour cette occurrence."
        return
    }

    saving.value = true
    let creee = false
    try {
        // Référence existante : choisie et pas déjà liée à cette cible
        let idReference = null
        if (modeReference.value === 'existante') {
            idReference = idDe(referenceChoisie.value, 'referenceID')
            if (!idReference) {
                error.value = "Choisissez une « Référence » dans la liste, ou créez-en une nouvelle."
                return
            }
            if (await dejaLie(idReference, cible, idIdentification)) {
                error.value = "Cette référence est déjà liée à cette cible."
                return
            }
        }

        // 1. Création de la référence si elle est nouvelle
        if (modeReference.value === 'nouvelle') {
            const nouvelle = await insertItem(API.references, {
                referenceType: nouveauType.value.trim(),
                reference: nouvelleReference.value.trim(),
                referenceRemarks: nouvellesRemarques.value
            })
            idReference = nouvelle?.referenceID
            if (!idReference) {
                throw new Error("l'API n'a pas renvoyé l'identifiant de la référence créée")
            }
            creee = true
        }

        // 2. Lien avec l'événement ou l'identification
        //    (reference + bibliographicResource : garde celui qui correspond à ton entité)
        if (cible === 'evenement') {
            await insertItem(API.liensEvenement, {
                event: { eventID: idEvent.value },
                reference: { referenceID: idReference },
                bibliographicResource: { referenceID: idReference }
            })
        } else {
            await insertItem(API.liensIdentification, {
                identification: { identificationID: idIdentification },
                reference: { referenceID: idReference },
                bibliographicResource: { referenceID: idReference }
            })
        }

        success.value = 'Ligne enregistrée.'
        resetForm()
        await chargerReferences()

        // Affiche la source qui vient de recevoir la ligne
        if (source.value !== cible) {
            source.value = cible          // le watcher recharge à la page 1
        } else {
            await rafraichir()
        }
    }
    catch (err) {
        error.value = creee
            ? "La référence a été créée mais pas liée : " + err.message
            : 'Erreur lors de l\'enregistrement : ' + err.message
        if (creee) await chargerReferences()     // elle sera proposée dans la recherche
    }
    finally {
        saving.value = false
    }
}

onMounted(async () => {
    try {
        await chargerOccurrence()      // nécessaire pour connaître l'événement
        // Références et identifications d'abord : utiles pour résoudre les liens
        await Promise.all([chargerReferences(), chargerIdentifications()])
        await chargerLignes()
    }
    catch (err) {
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
        <li class="breadcrumb-item active" aria-current="page">Références bibliographiques</li>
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
        <div class="card-header fw-semibold">
          Références de l'événement n° {{ idEvent }} et de l'occurrence n° {{ idOccurrence }}
        </div>

        <div class="card-body d-grid gap-3">

          <!-- Source affichée -->
          <div class="row g-2">
            <div class="col-md-4">
              <select class="form-select form-select-sm" v-model="source" aria-label="Références affichées">
                <option value="evenement">Références de l'événement</option>
                <option value="identification">Références des identifications</option>
              </select>
            </div>
          </div>

          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th scope="col">Type</th>
                  <th scope="col">Référence</th>
                  <th scope="col">Lié à</th>
                  <th scope="col">Remarques</th>
                </tr>
              </thead>

              <tbody>
                <tr v-if="loading">
                  <td colspan="4" class="text-center text-body-secondary">Chargement...</td>
                </tr>

                <tr v-else-if="lignes.length === 0">
                  <td colspan="4" class="text-center text-body-secondary">
                    Aucune référence bibliographique.
                  </td>
                </tr>

                <template v-else>
                  <tr v-for="l in lignes" :key="l.cle">
                    <td>{{ l.ref.referenceType }}</td>
                    <td>{{ l.ref.reference }}</td>
                    <td>{{ l.lieA }}</td>
                    <td>{{ l.ref.referenceRemarks }}</td>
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
              + Ajouter une référence
            </button>
          </div>

        </div>
      </div>

      <!-- Formulaire : ajouter une ligne -->
      <div v-if="showForm" class="card">
        <div class="card-header fw-semibold">Nouvelle référence</div>

        <form
          ref="formRef"
          class="card-body d-grid gap-3 needs-validation"
          novalidate
          @submit.prevent="enregistrer"
        >

          <!-- 1. Lier à -->
          <fieldset>
            <legend class="form-label fs-6">Lier à</legend>
            <div class="d-flex flex-wrap gap-3">
              <div class="form-check">
                <input id="lier-ev" class="form-check-input" type="radio" value="evenement" v-model="lierA" />
                <label class="form-check-label" for="lier-ev">L'événement</label>
              </div>
              <div class="form-check">
                <input id="lier-id" class="form-check-input" type="radio" value="identification" v-model="lierA" />
                <label class="form-check-label" for="lier-id">Une identification de cette occurrence</label>
              </div>
            </div>
          </fieldset>

          <div v-if="lierA === 'identification'" class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-identification">
                Identification<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`identification-${comboKey}`"
                v-model="identificationChoisie"
                :items="identificationItems"
                label-key="label"
                id-key="identificationID"
                input-id="f-identification"
                :invalid="submitted"
              />
            </div>
          </div>

          <!-- 2. Référence -->
          <fieldset>
            <legend class="form-label fs-6">Référence</legend>
            <div class="d-flex flex-wrap gap-3">
              <div class="form-check">
                <input id="ref-ex" class="form-check-input" type="radio" value="existante" v-model="modeReference" />
                <label class="form-check-label" for="ref-ex">Choisir une référence existante</label>
              </div>
              <div class="form-check">
                <input id="ref-nv" class="form-check-input" type="radio" value="nouvelle" v-model="modeReference" />
                <label class="form-check-label" for="ref-nv">Saisir une nouvelle référence</label>
              </div>
            </div>
          </fieldset>

          <div v-if="modeReference === 'existante'" class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-reference">
                Référence existante<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`reference-${comboKey}`"
                v-model="referenceChoisie"
                :items="referenceItems"
                label-key="label"
                id-key="referenceID"
                input-id="f-reference"
                :invalid="submitted"
              />
            </div>
          </div>

          <template v-else>
            <div class="row g-3">
              <div class="col-md-4">
                <label class="form-label" for="f-type">
                  Type<span class="text-danger"> *</span>
                </label>
                <input
                  id="f-type"
                  class="form-control"
                  type="text"
                  maxlength="50"
                  list="types-references"
                  placeholder="ex. Article, Livre, Site web"
                  required
                  v-model="nouveauType"
                />
                <datalist id="types-references">
                  <option v-for="t in typesExistants" :key="t" :value="t"></option>
                </datalist>
              </div>
              <div class="col-md">
                <label class="form-label" for="f-nouvelleReference">
                  Référence<span class="text-danger"> *</span>
                </label>
                <textarea
                  id="f-nouvelleReference"
                  class="form-control"
                  rows="3"
                  placeholder="Citation complète, DOI ou URL"
                  required
                  v-model="nouvelleReference"
                ></textarea>
              </div>
            </div>

            <div class="row g-3">
              <div class="col-md">
                <label class="form-label" for="f-remarques">Remarques</label>
                <textarea id="f-remarques" class="form-control" rows="2" v-model="nouvellesRemarques"></textarea>
              </div>
            </div>
          </template>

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