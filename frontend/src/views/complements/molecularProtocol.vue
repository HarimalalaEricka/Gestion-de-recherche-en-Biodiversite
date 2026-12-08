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
    molecularProtocols: 'molecular-protocols',
    protocols: 'protocols'
}

const success = ref('')
const error = ref('')

/* ------------------------------------------------------------------ */
/* Occurrence courante (uniquement pour les liens des onglets)         */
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

/* ------------------------------------------------------------------ */
/* Liste des protocoles (recherche uniquement)                         */
/* ------------------------------------------------------------------ */

const protocoleItems = ref([])

async function chargerProtocoles() {
    const data = await getItems(API.protocols)
    protocoleItems.value = (data.items ?? data ?? []).map(p => ({
        ...p,
        protocolName: p.protocolName ?? `Protocole #${p.protocolID}`
    }))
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

// Nom du protocole d'une ligne : via la liste chargée, sinon via l'objet imbriqué
function nomProtocole(l) {
    const id = l.protocol?.protocolID ?? l.protocolID
    return protocoleItems.value.find(p => p.protocolID === id)?.protocolName
        ?? l.protocol?.protocolName
        ?? ''
}

let lignesRequestId = 0

async function chargerLignes() {
    const requestId = ++lignesRequestId
    loading.value = true

    try {
        // Pas de filtre : les protocoles moléculaires ne dépendent pas de l'occurrence
        const { items, total: totalServeur } = await getItems(
            API.molecularProtocols,
            {},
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
        error.value = 'Erreur lors du chargement des protocoles moléculaires : ' + err.message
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
const comboKey = ref(0)          // change pour vider la liste de recherche

const protocoleChoisi = ref(null)
const assayType = ref('')
const remarques = ref('')

function ouvrirFormulaire() {
    success.value = ''
    error.value = ''
    showForm.value = true
}

function resetForm() {
    protocoleChoisi.value = null
    assayType.value = ''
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

async function enregistrer() {
    success.value = ''
    error.value = ''
    submitted.value = true
    formRef.value.classList.add('was-validated')

    if (!formRef.value.checkValidity()) return

    const idProtocole = idDe(protocoleChoisi.value, 'protocolID')
    if (!idProtocole) {
        error.value = "Choisissez un « Protocole » dans la liste."
        return
    }

    saving.value = true
    try {
        await insertItem(API.molecularProtocols, {
            assayType: assayType.value,
            molecularProtocolRemarks: remarques.value,
            protocol: { protocolID: idProtocole }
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
    // Les onglets ont besoin de l'événement / du dataset, mais cela ne doit pas bloquer la page
    chargerOccurrence().catch(() => {})
    try {
        // Les noms du tableau se mettent à jour dès que la liste des protocoles arrive (réactif)
        await Promise.all([chargerProtocoles(), chargerLignes()])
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
        <li class="breadcrumb-item active" aria-current="page">Protocoles moléculaires</li>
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
        <div class="card-header fw-semibold">Protocoles moléculaires</div>

        <div class="card-body d-grid gap-3">

          <div class="table-responsive">
            <table class="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th scope="col">Protocole</th>
                  <th scope="col">Type d'essai</th>
                  <th scope="col">Remarques</th>
                </tr>
              </thead>

              <tbody>
                <tr v-if="loading">
                  <td colspan="3" class="text-center text-body-secondary">Chargement...</td>
                </tr>

                <tr v-else-if="lignes.length === 0">
                  <td colspan="3" class="text-center text-body-secondary">
                    Aucun protocole moléculaire.
                  </td>
                </tr>

                <template v-else>
                  <tr v-for="l in lignes" :key="l.molecularProtocolID">
                    <td>{{ nomProtocole(l) }}</td>
                    <td>{{ l.assayType }}</td>
                    <td>{{ l.molecularProtocolRemarks }}</td>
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
                <option :value="1">5</option>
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
              + Ajouter un protocole
            </button>
          </div>

        </div>
      </div>

      <!-- Formulaire : ajouter une ligne -->
      <div v-if="showForm" class="card">
        <div class="card-header fw-semibold">Nouveau protocole moléculaire</div>

        <form
          ref="formRef"
          class="card-body d-grid gap-3 needs-validation"
          novalidate
          @submit.prevent="enregistrer"
        >

          <div class="row g-3">
            <!-- Protocole (recherche uniquement) -->
            <div class="col-md">
              <label class="form-label" for="f-protocole">
                Protocole<span class="text-danger"> *</span>
              </label>
              <SearchSelect
                :key="`protocole-${comboKey}`"
                v-model="protocoleChoisi"
                :items="protocoleItems"
                label-key="protocolName"
                id-key="protocolID"
                input-id="f-protocole"
                :invalid="submitted"
              />
            </div>

            <div class="col-md">
              <label class="form-label" for="f-assayType">Type d'essai</label>
              <input id="f-assayType" class="form-control" type="text" maxlength="250" v-model="assayType" placeholder="ex. PCR" />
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