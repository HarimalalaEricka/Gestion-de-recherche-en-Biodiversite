<script setup>
import { usePage } from '../../composables/usePage'
import { ref, computed, watch, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { insertItem, getItems, getItemById } from '../../services/api'
import SearchSelect from '../../components/SearchSelect.vue'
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
        // Table de liaison occurrence <-> matériel : une ligne de liaison = un matériel
        const { items, total: totalServeur } = await getItems(
            'occurrence-material-entitys',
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

        lignes.value = items.map(l => l.materialEntity).filter(Boolean)
        total.value = totalServeur ?? 0
    }
    catch (err) {
        if (gererAcces(e)) return
        if (requestId !== lignesRequestId) return
        lignes.value = []
        total.value = 0
        error.value = 'Erreur lors du chargement du matériel : ' + err.message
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
/* Listes de référence (catégories et types)                           */
/* ------------------------------------------------------------------ */

const categorieItems = ref([])
const typeItems = ref([])

async function chargerCategories() {
    const data = await getItems('material-entity-categorys')
    categorieItems.value = data.items ?? data ?? []
}

async function chargerTypes() {
    const data = await getItems('material-entity-types')
    typeItems.value = data.items ?? data ?? []
}

// SearchSelect peut renvoyer l'objet complet ou seulement l'id : on gère les deux
function idDe(valeur, cle) {
    if (valeur === null || valeur === undefined || valeur === '') return null
    return typeof valeur === 'object' ? valeur[cle] : valeur
}

/* ------------------------------------------------------------------ */
/* Création à la volée d'une catégorie / d'un type                     */
/* ------------------------------------------------------------------ */

const nouvelleCategorieOuverte = ref(false)
const nouvelleCategorie = ref('')
const creationCategorie = ref(false)

const nouveauTypeOuvert = ref(false)
const nouveauType = ref('')
const creationType = ref(false)

async function creerCategorie() {
    const libelle = nouvelleCategorie.value.trim()
    if (!libelle) return
    error.value = ''
    creationCategorie.value = true
    try {
        // Évite un doublon si la catégorie existe déjà (insensible à la casse)
        let item = categorieItems.value.find(c => c.category.toLowerCase() === libelle.toLowerCase())
        if (!item) {
            const cree = await insertItem('material-entity-categorys', { category: libelle })
            await chargerCategories()
            item = categorieItems.value.find(c => c.materialEntityCategoryID === cree?.materialEntityCategoryID)
                ?? categorieItems.value.find(c => c.category === libelle)
        }
        categorieChoisi.value = item ?? null
        comboKey.value++                       // force SearchSelect à afficher la sélection
        nouvelleCategorie.value = ''
        nouvelleCategorieOuverte.value = false
    }
    catch (err) {
        error.value = 'Erreur lors de la création de la catégorie : ' + err.message
    }
    finally {
        creationCategorie.value = false
    }
}

async function creerType() {
    const libelle = nouveauType.value.trim()
    if (!libelle) return
    error.value = ''
    creationType.value = true
    try {
        let item = typeItems.value.find(t => t.type.toLowerCase() === libelle.toLowerCase())
        if (!item) {
            const cree = await insertItem('material-entity-types', { type: libelle })
            await chargerTypes()
            item = typeItems.value.find(t => t.materialEntityTypeID === cree?.materialEntityTypeID)
                ?? typeItems.value.find(t => t.type === libelle)
        }
        typeChoisi.value = item ?? null
        comboKey.value++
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
    nouvelleCategorie.value = ''
    nouvelleCategorieOuverte.value = false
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

    const idCategorie = idDe(categorieChoisi.value, 'materialEntityCategoryID')
    const idType = idDe(typeChoisi.value, 'materialEntityTypeID')

    if (!idCategorie) {
        error.value = "Choisissez ou créez une « Catégorie »."
        return
    }
    if (!idType) {
        error.value = "Choisissez ou créez un « Type »."
        return
    }

    saving.value = true
    let materiel = null
    try {
        // 1. Création du matériel
        materiel = await insertItem('material-entitys', {
            institutionCode: institutionCode.value,
            collectionCode: collectionCode.value,
            catalogNumber: catalogNumber.value,
            preparations: preparations.value,
            disposition: disposition.value,
            materialEntityRemarks: remarques.value,
            materialEntityCategory: { materialEntityCategoryID: idCategorie },
            materialEntityType: { materialEntityTypeID: idType }
        })

        if (!materiel?.materialEntityID) {
            throw new Error("l'API n'a pas renvoyé l'identifiant du matériel créé")
        }

        // 2. Liaison avec l'occurrence
        await insertItem('occurrence-material-entitys', {
            occurrence: { occurrenceID: idOccurrence },
            materialEntity: { materialEntityID: materiel.materialEntityID }
        })

        success.value = 'Ligne enregistrée.'
        resetForm()
        await rafraichir()
    }
    catch (err) {
        error.value = materiel?.materialEntityID
            ? "Le matériel a été créé mais pas lié à l'occurrence : " + err.message
            : 'Erreur lors de l\'enregistrement : ' + err.message
    }
    finally {
        saving.value = false
    }
}

onMounted(async () => {
    // Chargements indépendants : une erreur de l'un ne bloque pas les autres
    chargerOccurrence().catch(err => {
        if (gererAcces(err)) return
        error.value = 'Erreur lors du chargement de l\'occurrence : ' + err.message
    })
    chargerLignes()
    try {
        await Promise.all([chargerCategories(), chargerTypes()])
    }
    catch (err) {
        error.value = 'Erreur lors du chargement des listes : ' + err.message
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
        <li class="breadcrumb-item active" aria-current="page">Matériel / collection</li>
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
                  <tr v-for="l in lignes" :key="l.materialEntityID">
                    <td>{{ l.institutionCode }}</td>
                    <td>{{ l.collectionCode }}</td>
                    <td>{{ l.catalogNumber }}</td>
                    <td>{{ l.materialEntityCategory?.category }}</td>
                    <td>{{ l.materialEntityType?.type }}</td>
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
          <div v-if="error && !showForm" class="alert alert-danger mb-0" role="alert">{{ error }}</div>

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
            <!-- Catégorie -->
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

              <button
                v-if="!nouvelleCategorieOuverte"
                type="button"
                class="btn btn-link btn-sm px-0"
                @click="nouvelleCategorieOuverte = true"
              >
                + Nouvelle catégorie
              </button>

              <div v-else class="input-group input-group-sm mt-2">
                <input
                  class="form-control"
                  type="text"
                  maxlength="50"
                  placeholder="Nom de la nouvelle catégorie"
                  aria-label="Nouvelle catégorie"
                  v-model="nouvelleCategorie"
                  @keydown.enter.prevent="creerCategorie"
                />
                <button type="button" class="btn btn-outline-primary" :disabled="creationCategorie || !nouvelleCategorie.trim()" @click="creerCategorie">
                  {{ creationCategorie ? '...' : 'Créer' }}
                </button>
                <button type="button" class="btn btn-outline-secondary" :disabled="creationCategorie" @click="nouvelleCategorieOuverte = false">
                  Annuler
                </button>
              </div>
            </div>

            <!-- Type -->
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
                  maxlength="50"
                  placeholder="Nom du nouveau type"
                  aria-label="Nouveau type"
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
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-institutionCode">Code de l'institution</label>
              <input id="f-institutionCode" class="form-control" type="text" maxlength="250" v-model="institutionCode" placeholder="ex. TPF" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-collectionCode">Code de la collection</label>
              <input id="f-collectionCode" class="form-control" type="text" maxlength="250" v-model="collectionCode" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-catalogNumber">Numéro de catalogue</label>
              <input id="f-catalogNumber" class="form-control" type="text" maxlength="250" v-model="catalogNumber" />
            </div>
          </div>

          <div class="row g-3">
            <div class="col-md">
              <label class="form-label" for="f-preparations">Préparations</label>
              <input id="f-preparations" class="form-control" type="text" v-model="preparations" />
            </div>
            <div class="col-md">
              <label class="form-label" for="f-disposition">Disposition</label>
              <input id="f-disposition" class="form-control" type="text" maxlength="250" v-model="disposition" placeholder="ex. En collection" />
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