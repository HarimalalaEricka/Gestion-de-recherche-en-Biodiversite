<script setup>
import { usePage } from '../../composables/usePage'
import { ref, computed } from 'vue'
import { useRoute } from 'vue-router'
import SearchSelect from '../../components/SearchSelect.vue'

usePage()
const route = useRoute()

const idOccurrence = Number(route.params.idOccurrence)
// À renseigner avec getItemById('occurrences', idOccurrence), comme dans la page des mesures
const idEvent = ref(0)
const idDataset = ref(0)

/* ------------------------------------------------------------------ */
/* Tableau (données de test, à remplacer par getItems)                 */
/* ------------------------------------------------------------------ */

const lignes = ref([
    {
        id: 1,
        type: "Prédation",
        cible: "#15 Brookesia micra",
        description: "Capture observée à l'aube"
    },
    {
        id: 2,
        type: "Parasitisme",
        cible: "#22 Oxyuris sp.",
        description: "Parasite relevé à l'examen"
    },
    {
        id: 3,
        type: "Pollinisation",
        cible: "#31 Ravenala madagascariensis",
        description: "Visite de fleurs"
    }
])
const loading = ref(false)
const page = ref(1)
const perPage = ref(5)
const total = computed(() => lignes.value.length)
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / perPage.value)))

/* ------------------------------------------------------------------ */
/* Formulaire d'ajout                                                  */
/* ------------------------------------------------------------------ */

const typeItems = ref([{organismInteractionTypeID: 1, type: "Prédation"}, {organismInteractionTypeID: 2, type: "Parasitisme"}, {organismInteractionTypeID: 3, type: "Pollinisation"}, {organismInteractionTypeID: 4, type: "Compétition"}])
const cibleItems = ref([{occurrenceID: 15, label: "#15 Brookesia micra"}, {occurrenceID: 22, label: "#22 Oxyuris sp."}, {occurrenceID: 31, label: "#31 Ravenala madagascariensis"}])

const showForm = ref(false)
const formRef = ref(null)
const saving = ref(false)
const success = ref('')
const error = ref('')
const submitted = ref(false)
const comboKey = ref(0)          // change pour vider les listes de recherche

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
    submitted.value = false
    comboKey.value++
    formRef.value?.classList.remove('was-validated')
}

function fermerFormulaire() {
    showForm.value = false
    error.value = ''
    resetForm()
}

function enregistrer() {
    success.value = ''
    error.value = ''
    submitted.value = true
    formRef.value.classList.add('was-validated')

    if (!formRef.value.checkValidity()) return

    if (!typeChoisi.value) {
        error.value = "Choisissez « Type d'interaction » dans la liste."
        return
    }
    if (!cibleChoisi.value) {
        error.value = "Choisissez « Occurrence cible » dans la liste."
        return
    }

    // TODO : insertItem('organism-interactions', { ... }) puis recharger la liste
    success.value = 'Ligne enregistrée.'
    resetForm()
}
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
      <li class="nav-item"><router-link class="nav-link" :to="`/saisie/saisie-observations/${idEvent}`">2 Observations</router-link></li>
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
        <div class="card-header fw-semibold">Interactions de l'occurrence n° {{ idOccurrence }}</div>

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
                  <tr v-for="l in lignes" :key="l.id">
                    <td>{{ l.type }}</td>
                    <td>{{ l.cible }}</td>
                    <td>{{ l.description }}</td>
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
            </div>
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