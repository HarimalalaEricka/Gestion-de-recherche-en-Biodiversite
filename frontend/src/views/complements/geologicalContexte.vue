<script setup>
import { usePage } from '../../composables/usePage'
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { insertItem, getItems, getItemById } from '../../services/api'
import { useAccessError } from '../../composables/useAccessError'

usePage()
const route = useRoute()
const { gererAcces } = useAccessError()

const idOccurrence = Number(route.params.idOccurrence)
const idEvent = ref(0)
const idDataset = ref(0)

const success = ref('')
const error = ref('')

/* ------------------------------------------------------------------ */
/* Occurrence courante (pour les liens des onglets)                    */
/* ------------------------------------------------------------------ */

async function chargerOccurrence() {
    const occ = await getItemById('occurrences', idOccurrence)
    idEvent.value = occ?.event?.eventID ?? occ?.eventID ?? 0
    idDataset.value = occ?.event?.dataset?.datasetID ?? occ?.event?.datasetID ?? 0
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
        const { items, total: totalServeur } = await getItems(
            'geological-contexts',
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
        error.value = 'Erreur lors du chargement des lignes : ' + err.message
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
/* Formulaire d'ajout                                                  */
/* ------------------------------------------------------------------ */

const showForm = ref(false)
const formRef = ref(null)
const saving = ref(false)
const submitted = ref(false)

const groupe = ref('')
const formation = ref('')
const membre = ref('')
const bed = ref('')
const periodeDebut = ref('')
const periodeFin = ref('')
const etageDebut = ref('')
const etageFin = ref('')

function ouvrirFormulaire() {
    success.value = ''
    error.value = ''
    showForm.value = true
}

function resetForm() {
    groupe.value = ''
    formation.value = ''
    membre.value = ''
    bed.value = ''
    periodeDebut.value = ''
    periodeFin.value = ''
    etageDebut.value = ''
    etageFin.value = ''
    submitted.value = false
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

    saving.value = true
    try {
        await insertItem('geological-contexts', {
            occurrence: {
                occurrenceID: idOccurrence
            },
            group: groupe.value,
            formation: formation.value,
            member: membre.value,
            bed: bed.value,
            earliestPeriodOrLowestSystem: periodeDebut.value,
            latestPeriodOrHighestSystem: periodeFin.value,
            earliestAgeOrLowestStage: etageDebut.value,
            latestAgeOrHighestStage: etageFin.value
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
    // Les deux chargements sont indépendants : une erreur de l'un ne bloque pas l'autre
    chargerOccurrence().catch(err => {
        if (gererAcces(err)) return
        error.value = 'Erreur lors du chargement de l\'occurrence : ' + err.message
    })
    await chargerLignes()
})
</script>

<template>
  <main id="content" class="p-4 d-grid gap-4 align-content-start">

    <nav class="page-breadcrumb breadcrumb" aria-label="Fil d'Ariane">
      <ol class="breadcrumb mb-0">
        <li class="breadcrumb-item"><router-link to="/accueil">Accueil</router-link></li>
        <li class="breadcrumb-item"><router-link to="/saisie/saisie-contexte">Saisie</router-link></li>
        <li class="breadcrumb-item"><router-link :to="`/saisie/saisie-complements/${idOccurrence}`">Saisie : compléments</router-link></li>
        <li class="breadcrumb-item active" aria-current="page">Contexte géologique</li>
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
        <div class="card-header fw-semibold">Contextes géologiques</div>

        <div class="card-body d-grid gap-3">

          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th scope="col">Groupe</th>
                  <th scope="col">Formation</th>
                  <th scope="col">Membre</th>
                  <th scope="col">Couche</th>
                  <th scope="col">Période (début → fin)</th>
                  <th scope="col">Étage (début → fin)</th>
                </tr>
              </thead>

              <tbody>
                <tr v-if="loading">
                  <td colspan="6" class="text-center text-body-secondary">Chargement...</td>
                </tr>

                <tr v-else-if="lignes.length === 0">
                  <td colspan="6" class="text-center text-body-secondary">
                    Aucun contexte géologique.
                  </td>
                </tr>

                <template v-else>
                  <tr v-for="l in lignes" :key="l.geologicalContextID">
                    <td>{{ l.group }}</td>
                    <td>{{ l.formation }}</td>
                    <td>{{ l.member }}</td>
                    <td>{{ l.bed }}</td>
                    <td>{{ l.earliestPeriodOrLowestSystem }} → {{ l.latestPeriodOrHighestSystem }}</td>
                    <td>{{ l.earliestAgeOrLowestStage }} → {{ l.latestAgeOrHighestStage }}</td>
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
              + Ajouter un contexte
            </button>
          </div>

        </div>
      </div>

      <!-- Formulaire : ajouter une ligne -->
      <div v-if="showForm" class="card">
        <div class="card-header fw-semibold">Nouveau contexte géologique</div>

        <form
          ref="formRef"
          class="card-body d-grid gap-3 needs-validation"
          novalidate
          @submit.prevent="enregistrer"
        >

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-groupe">Groupe</label>
              <input id="f-groupe" class="form-control" type="text" v-model="groupe" placeholder="ex. Karoo" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-formation">Formation</label>
              <input id="f-formation" class="form-control" type="text" v-model="formation" placeholder="ex. Isalo II" />
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-membre">Membre</label>
              <input id="f-membre" class="form-control" type="text" v-model="membre" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-bed">Couche</label>
              <input id="f-bed" class="form-control" type="text" v-model="bed" placeholder="ex. B3" />
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-periodeDebut">Période / système le plus ancien</label>
              <input id="f-periodeDebut" class="form-control" type="text" v-model="periodeDebut" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-periodeFin">Période / système le plus récent</label>
              <input id="f-periodeFin" class="form-control" type="text" v-model="periodeFin" />
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-etageDebut">Âge / étage le plus ancien</label>
              <input id="f-etageDebut" class="form-control" type="text" v-model="etageDebut" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-etageFin">Âge / étage le plus récent</label>
              <input id="f-etageFin" class="form-control" type="text" v-model="etageFin" />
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