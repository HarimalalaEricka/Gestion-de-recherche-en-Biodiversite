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
        sequence: "ATGCGTAC…",
        protocole: "COI barcoding",
        entite: "TPF-ADN-009",
        lectures: 1520,
        total: 48200,
        identification: "Buteo brachypterus"
    },
    {
        id: 2,
        sequence: "GGCTAAC…",
        protocole: "16S métabarcoding",
        entite: "UA-1187",
        lectures: 830,
        total: 51030,
        identification: "—"
    },
    {
        id: 3,
        sequence: "TTAGCCA…",
        protocole: "COI barcoding",
        entite: "TPF-0042",
        lectures: 2210,
        total: 47640,
        identification: "Brookesia micra"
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

const sequenceItems = ref([{nucleotideSequenceID: 1, label: "ATGCGTAC…"}, {nucleotideSequenceID: 2, label: "GGCTAAC…"}, {nucleotideSequenceID: 3, label: "TTAGCCA…"}])
const protocoleItems = ref([{molecularProtocolID: 1, label: "COI barcoding"}, {molecularProtocolID: 2, label: "16S métabarcoding"}])
const entiteItems = ref([{materialEntityID: 1, label: "TPF-ADN-009"}, {materialEntityID: 2, label: "UA-1187"}, {materialEntityID: 3, label: "TPF-0042"}])
const identificationItems = ref([{identificationID: 1, label: "Buteo brachypterus"}, {identificationID: 2, label: "Brookesia micra"}])

const showForm = ref(false)
const formRef = ref(null)
const saving = ref(false)
const success = ref('')
const error = ref('')
const submitted = ref(false)
const comboKey = ref(0)          // change pour vider les listes de recherche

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

    if (!sequenceChoisi.value) {
        error.value = "Choisissez « Séquence » dans la liste."
        return
    }
    if (!protocoleChoisi.value) {
        error.value = "Choisissez « Protocole moléculaire » dans la liste."
        return
    }
    if (!entiteChoisi.value) {
        error.value = "Choisissez « Entité matérielle » dans la liste."
        return
    }

    // TODO : insertItem('nucleotide-analyses', { ... }) puis recharger la liste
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
        <li class="breadcrumb-item active" aria-current="page">Analyse ADN</li>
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
                  <tr v-for="l in lignes" :key="l.id">
                    <td>{{ l.sequence }}</td>
                    <td>{{ l.protocole }}</td>
                    <td>{{ l.entite }}</td>
                    <td>{{ l.lectures }}</td>
                    <td>{{ l.total }}</td>
                    <td>{{ l.identification }}</td>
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
            </div>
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
            </div>
          </div>

          <div class="row g-3">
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
            </div>
            <div class="col-md">
              <label class="form-label" for="f-identification">Identification (optionnel)</label>
              <SearchSelect
                :key="`identification-${comboKey}`"
                v-model="identificationChoisi"
                :items="identificationItems"
                label-key="label"
                id-key="identificationID"
                input-id="f-identification"
                :invalid="submitted"
              />
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-nbLectures">Nombre de lectures</label>
              <input id="f-nbLectures" class="form-control" type="number" step="any" v-model="nbLectures" placeholder="ex. 1520" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-totalLectures">Total des lectures</label>
              <input id="f-totalLectures" class="form-control" type="number" step="any" v-model="totalLectures" placeholder="ex. 48200" />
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