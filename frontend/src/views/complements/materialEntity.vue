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
        institution: "TPF",
        collection: "Oiseaux",
        catalogue: "TPF-0042",
        categorie: "Spécimen",
        type: "Plume",
        disposition: "En collection"
    },
    {
        id: 2,
        institution: "UA",
        collection: "Mammifères",
        catalogue: "UA-1187",
        categorie: "Échantillon",
        type: "Tissu",
        disposition: "Prêté"
    },
    {
        id: 3,
        institution: "TPF",
        collection: "ADN",
        catalogue: "TPF-ADN-009",
        categorie: "Échantillon",
        type: "Extrait d'ADN",
        disposition: "En collection"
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

const categorieItems = ref([{materialEntityCategoryID: 1, category: "Spécimen"}, {materialEntityCategoryID: 2, category: "Échantillon"}, {materialEntityCategoryID: 3, category: "Culture"}])
const typeItems = ref([{materialEntityTypeID: 1, type: "Plume"}, {materialEntityTypeID: 2, type: "Tissu"}, {materialEntityTypeID: 3, type: "Os"}, {materialEntityTypeID: 4, type: "Extrait d'ADN"}])

const showForm = ref(false)
const formRef = ref(null)
const saving = ref(false)
const success = ref('')
const error = ref('')
const submitted = ref(false)
const comboKey = ref(0)          // change pour vider les listes de recherche

const categorieChoisi = ref(null)
const typeChoisi = ref(null)
const institutionCode = ref('')
const collectionCode = ref('')
const catalogNumber = ref('')
const preparations = ref('')
const disposition = ref('')
const remarques = ref('')

function ouvrirFormulaire() {
    success.value = ''
    error.value = ''
    showForm.value = true
}

function resetForm() {
    categorieChoisi.value = null
    typeChoisi.value = null
    institutionCode.value = ''
    collectionCode.value = ''
    catalogNumber.value = ''
    preparations.value = ''
    disposition.value = ''
    remarques.value = ''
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

    if (!categorieChoisi.value) {
        error.value = "Choisissez « Catégorie » dans la liste."
        return
    }
    if (!typeChoisi.value) {
        error.value = "Choisissez « Type » dans la liste."
        return
    }

    // TODO : insertItem('material-entities', { ... }) puis recharger la liste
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
        <li class="breadcrumb-item active" aria-current="page">Matériel / collection</li>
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
        <div class="card-header fw-semibold">Matériel de l'occurrence n° {{ idOccurrence }}</div>

        <div class="card-body d-grid gap-3">

          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th scope="col">Institution</th>
                  <th scope="col">Collection</th>
                  <th scope="col">N° de catalogue</th>
                  <th scope="col">Catégorie</th>
                  <th scope="col">Type</th>
                  <th scope="col">Disposition</th>
                </tr>
              </thead>

              <tbody>
                <tr v-if="loading">
                  <td colspan="6" class="text-center text-body-secondary">Chargement...</td>
                </tr>

                <tr v-else-if="lignes.length === 0">
                  <td colspan="6" class="text-center text-body-secondary">
                    Aucun matériel pour cette occurrence.
                  </td>
                </tr>

                <template v-else>
                  <tr v-for="l in lignes" :key="l.id">
                    <td>{{ l.institution }}</td>
                    <td>{{ l.collection }}</td>
                    <td>{{ l.catalogue }}</td>
                    <td>{{ l.categorie }}</td>
                    <td>{{ l.type }}</td>
                    <td>{{ l.disposition }}</td>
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
              + Ajouter un matériel
            </button>
          </div>

        </div>
      </div>

      <!-- Formulaire : ajouter une ligne -->
      <div v-if="showForm" class="card">
        <div class="card-header fw-semibold">Nouveau matériel</div>

        <form
          ref="formRef"
          class="card-body d-grid gap-3 needs-validation"
          novalidate
          @submit.prevent="enregistrer"
        >

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-categorie">
                Catégorie<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`categorie-${comboKey}`"
                v-model="categorieChoisi"
                :items="categorieItems"
                label-key="category"
                id-key="materialEntityCategoryID"
                input-id="f-categorie"
                :invalid="submitted"
              />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-type">
                Type<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`type-${comboKey}`"
                v-model="typeChoisi"
                :items="typeItems"
                label-key="type"
                id-key="materialEntityTypeID"
                input-id="f-type"
                :invalid="submitted"
              />
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-institutionCode">Code de l'institution</label>
              <input id="f-institutionCode" class="form-control" type="text" v-model="institutionCode" placeholder="ex. TPF" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-collectionCode">Code de la collection</label>
              <input id="f-collectionCode" class="form-control" type="text" v-model="collectionCode" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-catalogNumber">Numéro de catalogue</label>
              <input id="f-catalogNumber" class="form-control" type="text" v-model="catalogNumber" />
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-preparations">Préparations</label>
              <input id="f-preparations" class="form-control" type="text" v-model="preparations" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-disposition">Disposition</label>
              <input id="f-disposition" class="form-control" type="text" v-model="disposition" placeholder="ex. En collection" />
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-remarques">Remarques</label>
              <textarea id="f-remarques" class="form-control" rows="3" v-model="remarques"></textarea>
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