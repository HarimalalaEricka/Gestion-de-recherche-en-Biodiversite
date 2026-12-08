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

const success = ref('')
const error = ref('')

/* ------------------------------------------------------------------ */
/* Occurrence courante (événement, dataset et organisme)               */
/* ------------------------------------------------------------------ */

const occurrence = ref(null)
const nomOrganisme = computed(() => occurrence.value?.organism?.organismName ?? '')

async function chargerOccurrence() {
    const occ = await getItemById('occurrences', idOccurrence)
    occurrence.value = occ
    idEvent.value = occ?.event?.eventID ?? occ?.eventID ?? 0
    idDataset.value = occ?.event?.dataset?.datasetID ?? occ?.event?.datasetID ?? 0
}

// Libellé d'une occurrence : « #ID Nom de l'organisme »
function libelleOccurrence(o) {
    if (!o) return ''
    return `#${o.occurrenceID} ${o.organism?.organismName ?? ''}`.trim()
}

/* ------------------------------------------------------------------ */
/* Tableau (pagination côté backend)                                   */
/* ------------------------------------------------------------------ */

const lignes = ref([])
const total = ref(0)
const loading = ref(false)
const page = ref(1)
const perPage = ref(10)

const totalPages = computed(() => Math.max(1, Math.ceil(total.value / perPage.value)))

let lignesRequestId = 0

async function chargerLignes() {
    const requestId = ++lignesRequestId
    loading.value = true

    try {
        // Interactions dont l'occurrence source est l'occurrence courante
        const { items, total: totalServeur } = await getItems(
            'organism-interactions',
            { 'occurrence.occurrenceID': idOccurrence },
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
        error.value = 'Erreur lors du chargement des interactions : ' + err.message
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
/* Listes de référence (types d'interaction et occurrences cibles)     */
/* ------------------------------------------------------------------ */

const typeItems = ref([])
const cibleItems = ref([])

async function chargerTypes() {
    const data = await getItems('organism-interaction-types')
    typeItems.value = data.items ?? data ?? []
}

async function chargerCibles() {
    // Occurrences du même événement, sauf l'occurrence courante
    const data = await getItems('occurrences', { eventID: idEvent.value })
    const occurrences = data.items ?? data ?? []

    cibleItems.value = occurrences
        .filter(o => (o.event?.eventID ?? o.eventID) === idEvent.value)   // sécurité si le filtre est ignoré
        .filter(o => o.occurrenceID !== idOccurrence)
        .map(o => ({ occurrenceID: o.occurrenceID, label: libelleOccurrence(o) }))
}

// Libellé de la cible d'une interaction : on retombe sur cibleItems si
// l'objet imbriqué ne contient pas l'organisme
function libelleCible(l) {
    const cible = l.occurrenceID1
    if (cible?.organism?.organismName) return libelleOccurrence(cible)
    return cibleItems.value.find(c => c.occurrenceID === cible?.occurrenceID)?.label
        ?? libelleOccurrence(cible)
}

// SearchSelect peut renvoyer l'objet complet ou seulement l'id : on gère les deux
function idDe(valeur, cle) {
    if (valeur === null || valeur === undefined || valeur === '') return null
    return typeof valeur === 'object' ? valeur[cle] : valeur
}

/* ------------------------------------------------------------------ */
/* Création à la volée d'un type d'interaction                         */
/* ------------------------------------------------------------------ */

const nouveauTypeOuvert = ref(false)
const nouveauType = ref('')
const creationType = ref(false)

async function creerType() {
    const libelle = nouveauType.value.trim()
    if (!libelle) return
    error.value = ''
    creationType.value = true
    try {
        // Évite un doublon si le type existe déjà (insensible à la casse)
        let item = typeItems.value.find(t => t.type?.toLowerCase() === libelle.toLowerCase())
        if (!item) {
            const cree = await insertItem('organism-interaction-types', { type: libelle })
            await chargerTypes()
            item = typeItems.value.find(t => t.organismInteractionTypeID === cree?.organismInteractionTypeID)
                ?? typeItems.value.find(t => t.type === libelle)
        }
        typeChoisi.value = item ?? null
        comboKey.value++                       // force SearchSelect à afficher la sélection
        nouveauType.value = ''
        nouveauTypeOuvert.value = false
    }
    catch (err) {
        error.value = 'Erreur lors de la création du type : ' + err.message
    }
    finally {
        creationType.value = false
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

const typeChoisi = ref(null)
const cibleChoisi = ref(null)
const description = ref('')

function ouvrirFormulaire() {
    success.value = ''
    error.value = ''
    showForm.value = true
}

function resetForm() {
    typeChoisi.value = null
    cibleChoisi.value = null
    description.value = ''
    nouveauType.value = ''
    nouveauTypeOuvert.value = false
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

    const idType = idDe(typeChoisi.value, 'organismInteractionTypeID')
    const idCible = idDe(cibleChoisi.value, 'occurrenceID')

    if (!idType) {
        error.value = "Choisissez ou créez un « Type d'interaction »."
        return
    }
    if (!idCible) {
        error.value = "Choisissez une « Occurrence cible » dans la liste."
        return
    }
    if (!idEvent.value) {
        error.value = "Événement introuvable pour cette occurrence."
        return
    }

    saving.value = true
    try {
        await insertItem('organism-interactions', {
            organismInteractionDescription: description.value,
            occurrence: { occurrenceID: idOccurrence },     // source
            occurrenceID1: { occurrenceID: idCible },         // cible (OccurrenceID_1)
            event: { eventID: idEvent.value },
            organismInteractionType: { organismInteractionTypeID: idType }
        })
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
        await Promise.all([chargerLignes(), chargerTypes(), chargerCibles()])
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
        <li class="breadcrumb-item active" aria-current="page">Interactions entre organismes</li>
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

    <!-- L'occurrence source est l'occurrence courante (idOccurrence) et l'événement est idEvent. -->
    <div>

      <!-- Liste -->
      <div class="card">
        <div class="card-header fw-semibold">
          Interactions de l'occurrence n° {{ idOccurrence }}
          <span v-if="nomOrganisme" class="fw-normal text-body-secondary">
            — {{ nomOrganisme }}
          </span>
        </div>

        <div class="card-body d-grid gap-3">

          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th scope="col">Type</th>
                  <th scope="col">Occurrence cible</th>
                  <th scope="col">Description</th>
                </tr>
              </thead>

              <tbody>
                <tr v-if="loading">
                  <td colspan="3" class="text-center text-body-secondary">Chargement...</td>
                </tr>

                <tr v-else-if="lignes.length === 0">
                  <td colspan="3" class="text-center text-body-secondary">
                    Aucune interaction pour cette occurrence.
                  </td>
                </tr>

                <template v-else>
                  <tr v-for="l in lignes" :key="l.organismInteractionID ?? l.organism_interactionID">
                    <td>{{ l.organismInteractionType?.type }}</td>
                    <td>{{ libelleCible(l) }}</td>
                    <td>{{ l.organismInteractionDescription }}</td>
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
              + Ajouter une interaction
            </button>
          </div>

        </div>
      </div>

      <!-- Formulaire : ajouter une ligne -->
      <div v-if="showForm" class="card">
        <div class="card-header fw-semibold">Nouvelle interaction</div>

        <form
          ref="formRef"
          class="card-body d-grid gap-3 needs-validation"
          novalidate
          @submit.prevent="enregistrer"
        >

          <div class="row g-3">
            <!-- Type d'interaction -->
            <div class="col-md">
              <label class="form-label" for="f-type">
                Type d'interaction<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`type-${comboKey}`"
                v-model="typeChoisi"
                :items="typeItems"
                label-key="type"
                id-key="organismInteractionTypeID"
                input-id="f-type"
                :invalid="submitted"
              />

              <button
                v-if="!nouveauTypeOuvert"
                type="button"
                class="btn btn-link btn-sm px-0"
                @click="nouveauTypeOuvert = true"
              >
                + Nouveau type
              </button>

              <div v-else class="input-group input-group-sm mt-2">
                <input
                  class="form-control"
                  type="text"
                  maxlength="500"
                  placeholder="Nom du nouveau type d'interaction"
                  aria-label="Nouveau type d'interaction"
                  v-model="nouveauType"
                  @keydown.enter.prevent="creerType"
                />
                <button type="button" class="btn btn-outline-primary" :disabled="creationType || !nouveauType.trim()" @click="creerType">
                  {{ creationType ? '...' : 'Créer' }}
                </button>
                <button type="button" class="btn btn-outline-secondary" :disabled="creationType" @click="nouveauTypeOuvert = false">
                  Annuler
                </button>
              </div>
            </div>

            <!-- Occurrence cible -->
            <div class="col-md">
              <label class="form-label" for="f-cible">
                Occurrence cible<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`cible-${comboKey}`"
                v-model="cibleChoisi"
                :items="cibleItems"
                label-key="label"
                id-key="occurrenceID"
                input-id="f-cible"
                :invalid="submitted"
              />
              <small class="text-body-secondary">Occurrences du même événement.</small>
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-description">Description</label>
              <textarea id="f-description" class="form-control" rows="3" v-model="description"></textarea>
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