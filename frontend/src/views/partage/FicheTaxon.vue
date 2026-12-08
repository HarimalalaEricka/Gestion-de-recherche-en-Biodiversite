<script setup>
import { usePage } from '../../composables/usePage'
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getItems, getItemById } from '../../services/api'
import { listerMediasTaxon, importerMediasTaxon } from '../../services/gbifMedia'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'

usePage()

const route = useRoute()
const router = useRouter()
const idTaxon = Number(route.params.idTaxon)

const STATUT_ABSENT = 'NOT_DETECTED'
const STATUTS = { DETECTED: 'Présent', NOT_DETECTED: 'Absent' }
const TYPES = {
  FOSSIL_SPECIMEN: 'Fossile',
  HUMAN_OBSERVATION: 'Observation humaine',
  MACHINE_OBSERVATION: 'Observation machine',
  PRESERVED_SPECIMEN: 'Spécimen conservé',
  MATERIAL_SPECIMEN: 'Spécimen matériel',
  LIVING_SPECIMEN: 'Spécimen vivant',
  MATERIAL_SAMPLE: 'Échantillon matériel'
}
const RANGS = [
  ['Règne', 'kingdom'], ['Embranchement', 'phylum'], ['Classe', 'taxonomicClass'],
  ['Ordre', 'order'], ['Famille', 'family'], ['Genre', 'genus'],
  ['Nom scientifique', 'scientificName']
]

const formatDate = (d) => (d ? new Date(d).toLocaleDateString('fr-FR') : '-')
const nomOrganisme = (o) =>
  o?.organismName || (o?.organismID ? `Organisme #${o.organismID}` : '-')

/* ---------- Identifications : une ligne par occurrence ---------- */
const loading = ref(false)
const identifications = ref([])
const page = ref(1)
const perPage = ref(10)

async function fetchIdentifications() {
  loading.value = true
  try {
    const { items } = await getItems(
      'identifications',
      { 'taxon.taxonID': idTaxon },
      { page: 1, perPage: 1000, sort: 'dateIdentified,desc' }
    )
    identifications.value = items
  } catch (e) {
    console.error('Erreur lors du chargement des identifications :', e)
    identifications.value = []
  } finally {
    loading.value = false
  }
}

// L'identification acceptée l'emporte, sinon la plus récente
const meilleure = (a, b) => {
  if (!!a.isAcceptedIdentification !== !!b.isAcceptedIdentification) {
    return !!a.isAcceptedIdentification
  }
  return new Date(a.dateIdentified) > new Date(b.dateIdentified)
}

const observations = computed(() => {
  const parOccurrence = new Map()
  for (const i of identifications.value) {
    const key = i.occurrence?.occurrenceID
    if (key == null) continue
    const courante = parOccurrence.get(key)
    if (!courante || meilleure(i, courante)) parOccurrence.set(key, i)
  }
  return [...parOccurrence.values()].sort(
    (a, b) => new Date(b.dateIdentified) - new Date(a.dateIdentified)
  )
})

const total = computed(() => observations.value.length)
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / perPage.value)))
const observationsPage = computed(() => {
  const debut = (page.value - 1) * perPage.value
  return observations.value.slice(debut, debut + perPage.value)
})
watch(perPage, () => { page.value = 1 })
watch(totalPages, (n) => { if (page.value > n) page.value = n })

/* ---------- Statistiques ---------- */
const nbDatasets = computed(() =>
  new Set(
    observations.value
      .map((i) => i.occurrence?.event?.dataset?.datasetID)
      .filter((x) => x != null)
  ).size
)

const periode = computed(() => {
  const annees = observations.value
    .map((i) => i.occurrence?.event?.eventDate)
    .filter(Boolean)
    .map((d) => new Date(d).getFullYear())
    .filter((y) => !Number.isNaN(y))
  if (!annees.length) return '-'
  const min = Math.min(...annees)
  const max = Math.max(...annees)
  return min === max ? String(min) : `${min} – ${max}`
})

/* ---------- Photos et mesures des occurrences ---------- */
const photos = ref(new Map()) // occurrenceID -> URLs
const mesures = ref([])

async function parOccurrence(endpoint, taille) {
  const ids = observations.value.map((i) => i.occurrence.occurrenceID)
  return Promise.all(
    ids.map(async (occId) => {
      try {
        const { items } = await getItems(
          endpoint,
          { 'occurrence.occurrenceID': occId },
          { page: 1, perPage: taille }
        )
        return [occId, items.filter((x) => x.occurrence?.occurrenceID === occId)]
      } catch (e) {
        console.error(`${endpoint}, occurrence ${occId} :`, e)
        return [occId, []]
      }
    })
  )
}

async function fetchPhotos() {
  const resultats = await parOccurrence('medias', 50)
  photos.value = new Map(
    resultats
      .map(([id, items]) => [id, items.map((m) => m.accessURI).filter(Boolean)])
      .filter(([, urls]) => urls.length)
  )
}

async function fetchMesures() {
  const resultats = await parOccurrence('measurement-or-facts', 200)
  mesures.value = resultats.flatMap(([, items]) => items)
}

const toNombre = (v) => {
  const s = String(v ?? '').trim().replace(',', '.')
  if (s === '') return null
  const n = Number(s)
  return Number.isFinite(n) ? n : null
}
const formatNombre = (n) => n.toLocaleString('fr-FR', { maximumFractionDigits: 3 })

const mesuresResume = computed(() => {
  const groupes = new Map()
  for (const m of mesures.value) {
    const n = toNombre(m.measurementValue)
    if (n === null) continue
    const type = m.measurementType?.measurementType ?? '-'
    const unite = m.measurementUnit?.measurementUnit ?? ''
    const key = `${type}|${unite}`
    const g = groupes.get(key) ?? { key, type, unite, min: n, max: n, nb: 0 }
    g.min = Math.min(g.min, n)
    g.max = Math.max(g.max, n)
    g.nb++
    groupes.set(key, g)
  }
  return [...groupes.values()].sort((a, b) => a.type.localeCompare(b.type, 'fr'))
})

/* ---------- Identificateurs ---------- */
const utilisateurs = ref(new Map()) // utilisateurId -> utilisateur

async function fetchUtilisateurs() {
  const ids = new Set(
    observations.value
      .map((i) => i.agent?.utilisateurId)
      .filter((id) => id != null && !utilisateurs.value.has(id))
  )
  await Promise.all(
    [...ids].map(async (id) => {
      try {
        utilisateurs.value.set(id, await getItemById('utilisateurs', id))
      } catch (e) {
        console.error(`Utilisateur ${id} :`, e)
      }
    })
  )
}

function nomIdentificateur(identification) {
  const id = identification.agent?.utilisateurId
  if (id == null) return '-'
  const u = utilisateurs.value.get(id)
  const nom = [u?.prenom, u?.nom].filter(Boolean).join(' ')
  return nom || u?.email || `Utilisateur #${id}`
}

/* ---------- Mes datasets ---------- */
// GET /datasets ne renvoie que les datasets de mes recherches (SecuredService)
const mesDatasets = ref(new Set())

async function fetchMesDatasets() {
  try {
    const { items } = await getItems('datasets', {}, { page: 1, perPage: 1000 })
    mesDatasets.value = new Set(items.map((d) => d.datasetID))
  } catch (e) {
    console.error('Erreur chargement de mes datasets :', e)
  }
}

const estAMoi = (identification) =>
  mesDatasets.value.has(identification?.occurrence?.event?.dataset?.datasetID)

/* ---------- Taxon et ses médias (GBIF) ---------- */
const taxon = ref(null)
const mediasTaxon = ref([])

async function fetchTaxon() {
  try {
    const t = await getItemById('taxons', idTaxon)
    taxon.value = t
    let medias = await listerMediasTaxon(t.taxonID)
    if (medias.length === 0 && t.gbifKey) {
      medias = await importerMediasTaxon(t.taxonID, t.gbifKey)
    }
    mediasTaxon.value = medias
  } catch (e) {
    console.error('Erreur taxon ou médias du taxon :', e)
  }
}

const galeries = computed(() => [
  {
    titre: 'Médias des occurrences',
    items: [...photos.value.values()].flat().slice(0, 6).map((url) => ({ url, legende: '' }))
  },
  {
    titre: 'Médias du taxon',
    items: mediasTaxon.value
      .map((m) => ({ url: m.accessURI, legende: m.comments || m.caption || '' }))
      .filter((p) => p.url)
      .slice(0, 6)
  }
])

/* ---------- Carte ---------- */
const mapEl = ref(null)
let map = null
let markersLayer = null

const lieux = computed(() => {
  const parPoint = new Map()
  for (const i of observations.value) {
    const loc = i.occurrence?.event?.location
    if (loc?.decimalLatitude == null || loc?.decimalLongitude == null) continue
    const key = `${loc.decimalLatitude},${loc.decimalLongitude}`
    const groupe = parPoint.get(key) ?? { loc, ids: [] }
    groupe.ids.push(i.occurrence.occurrenceID)
    parPoint.set(key, groupe)
  }
  return [...parPoint.values()]
})

const sansCoordonnees = computed(
  () => total.value - lieux.value.reduce((n, l) => n + l.ids.length, 0)
)

function el(tag, props = {}, parent) {
  const node = Object.assign(document.createElement(tag), props)
  parent?.appendChild(node)
  return node
}

function creerPopup({ loc, ids }) {
  const box = el('div')
  box.style.minWidth = '180px'
  el('div', {
    className: 'fw-semibold',
    textContent: [loc.locality?.trim(), loc.municipality].filter(Boolean).join(', ') || `Lieu #${loc.locationID}`
  }, box)
  el('div', { className: 'text-body-secondary small', textContent: `${loc.decimalLatitude}, ${loc.decimalLongitude}` }, box)
  el('div', { className: 'text-body-secondary mb-2', textContent: `${ids.length} observation(s)` }, box)

  for (const id of ids) {
    const bloc = el('div', { className: 'mb-2' }, box)
    if (estAMoi(observations.value.find((i) => i.occurrence.occurrenceID === id))) {
      const a = el('a', { href: '#', className: 'd-block', textContent: `Observation n° ${id}` }, bloc)
      a.addEventListener('click', (e) => {
        e.preventDefault()
        router.push(`/partage/detail-d-une-observation/${id}`)
      })
    } else {
      el('div', { textContent: `Observation n° ${id}` }, bloc)
    }
    const rangee = el('div', { className: 'd-flex flex-wrap gap-1 mt-1' }, bloc)
    for (const url of (photos.value.get(id) ?? []).slice(0, 3)) {
      const lien = el('a', { href: url, target: '_blank', rel: 'noopener' }, rangee)
      const img = el('img', { src: url, alt: `Photo de l'observation ${id}`, loading: 'lazy' }, lien)
      img.style.cssText = 'width:64px;height:64px;object-fit:cover;border-radius:4px'
    }
  }
  return box
}

function creerIcone(nb) {
  return L.divIcon({
    className: '',
    html: `<div style="position:relative;width:32px;height:40px">
      <i class="bi bi-geo-alt-fill" style="font-size:36px;line-height:1;color:#dc3545"></i>
      <span style="position:absolute;top:6px;left:0;width:100%;text-align:center;font:700 11px/1 sans-serif;color:#fff">${nb}</span>
    </div>`,
    iconSize: [32, 40],
    iconAnchor: [16, 38],
    popupAnchor: [0, -34]
  })
}

function dessinerMarqueurs() {
  if (!map) return
  markersLayer.clearLayers()
  const points = []
  for (const groupe of lieux.value) {
    const { decimalLatitude: lat, decimalLongitude: lng } = groupe.loc
    L.marker([lat, lng], { icon: creerIcone(groupe.ids.length) })
      .bindPopup(() => creerPopup(groupe), { maxWidth: 280 })
      .addTo(markersLayer)
    points.push([lat, lng])
  }
  if (points.length === 1) map.setView(points[0], 10)
  else if (points.length > 1) map.fitBounds(points, { padding: [30, 30], maxZoom: 12 })
}

watch(lieux, dessinerMarqueurs)
watch(observations, () => {
  fetchPhotos()
  fetchMesures()
  fetchUtilisateurs()
})

onMounted(() => {
  map = L.map(mapEl.value).setView([-18.9, 47.5], 5)
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; contributeurs <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
  }).addTo(map)
  markersLayer = L.layerGroup().addTo(map)
  fetchTaxon()
  fetchIdentifications()
  fetchMesDatasets()
})

onBeforeUnmount(() => {
  map?.remove()
  map = null
})
</script>

<template>
  <main id="content" class="p-4 d-grid gap-4 align-content-start">
    <nav class="page-breadcrumb breadcrumb" aria-label="Fil d'Ariane">
      <ol class="breadcrumb mb-0">
        <li class="breadcrumb-item"><router-link to="/accueil">Accueil</router-link></li>
        <li class="breadcrumb-item active" aria-current="page">
          <router-link to="/partage/fiche-taxon">Fiche taxon</router-link>
        </li>
      </ol>
    </nav>

    <h1 class="h3 mb-0">{{ taxon?.scientificName }}</h1>

    <ul class="list-unstyled mb-0 d-grid gap-1">
      <li v-for="[label, champ] in RANGS" :key="champ">
        <span class="text-body-secondary">{{ label }} :</span> {{ taxon?.[champ] || '-' }}
      </li>
    </ul>

    <div class="row row-cols-2 row-cols-lg-4 g-3">
      <div
        v-for="[valeur, label] in [[total, 'observations'], [nbDatasets, 'datasets'], [lieux.length, 'lieux'], [periode, 'période']]"
        :key="label" class="col"
      >
        <div class="card"><div class="card-body">
          <div class="fs-3 fw-semibold">{{ valeur }}</div>
          <div class="text-body-secondary">{{ label }}</div>
        </div></div>
      </div>
    </div>

    <div class="row g-4">
      <div class="col-lg-8 d-grid gap-3 align-content-start">
        <div class="card overflow-hidden">
          <div class="card-header fw-semibold">Carte des observations</div>
          <div ref="mapEl" style="height: 400px; isolation: isolate" role="region" aria-label="Carte des observations du taxon"></div>
          <div v-if="!loading && sansCoordonnees > 0" class="card-footer small text-body-secondary">
            {{ sansCoordonnees }} observation(s) sans coordonnées ne sont pas affichées.
          </div>
        </div>

        <div class="card">
          <div class="card-header fw-semibold">Observations</div>
          <div class="card-body d-grid gap-3">
            <div class="table-responsive">
              <table class="table table-hover align-middle mb-0">
                <thead>
                  <tr>
                    <th scope="col">Organisme</th>
                    <th scope="col">Détection</th>
                    <th scope="col">Type d'enregistrement</th>
                    <th scope="col">Nombre d'individus</th>
                    <th scope="col">Identifiée par</th>
                    <th scope="col">Date de l'événement</th>
                    <th scope="col">Lieu</th>
                    <th scope="col"></th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-if="loading">
                    <td colspan="8" class="text-center text-body-secondary py-4">
                      <span class="spinner-border spinner-border-sm me-2"></span>Chargement des observations...
                    </td>
                  </tr>
                  <tr v-else-if="observationsPage.length === 0">
                    <td colspan="8" class="text-center text-body-secondary py-4">Aucune observation pour ce taxon.</td>
                  </tr>
                  <template v-else>
                    <tr v-for="i in observationsPage" :key="i.occurrence.occurrenceID">
                      <td>{{ nomOrganisme(i.occurrence.organism) }}</td>
                      <td>
                        <span class="badge" :class="i.occurrence.occurrenceStatus === STATUT_ABSENT ? 'text-bg-secondary' : 'text-bg-success'">
                          {{ STATUTS[i.occurrence.occurrenceStatus] ?? '-' }}
                        </span>
                      </td>
                      <td>{{ TYPES[i.occurrence.basisOfRecord] ?? i.occurrence.basisOfRecord ?? '-' }}</td>
                      <td>{{ i.occurrence.individualCount ?? '—' }}</td>
                      <td>{{ nomIdentificateur(i) }}</td>
                      <td>{{ formatDate(i.occurrence.event?.eventDate) }}</td>
                      <td>{{ i.occurrence.event?.location?.municipality ?? '-' }}</td>
                      <td class="text-nowrap">
                        <div v-if="estAMoi(i)" class="d-flex flex-wrap gap-1">
                          <router-link class="btn btn-sm btn-outline-secondary" :to="`/partage/detail-d-une-observation/${i.occurrence.occurrenceID}`">Détails</router-link>
                          <router-link class="btn btn-sm btn-outline-primary" :to="`/saisie/saisie-identification/${i.occurrence.occurrenceID}`">Identification</router-link>
                        </div>
                      </td>
                    </tr>
                  </template>
                </tbody>
              </table>
            </div>

            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2">
              <small class="text-body-secondary">{{ total }} observation(s)</small>
              <div class="d-flex align-items-center gap-2">
                <select v-model.number="perPage" class="form-select form-select-sm w-auto" aria-label="Observations par page">
                  <option v-for="n in [5, 10, 20]" :key="n" :value="n">{{ n }}</option>
                </select>
                <button type="button" class="btn btn-sm btn-outline-secondary" :disabled="page <= 1 || loading" @click="page--">Précédent</button>
                <span class="small">Page {{ page }} / {{ totalPages }}</span>
                <button type="button" class="btn btn-sm btn-outline-secondary" :disabled="page >= totalPages || loading" @click="page++">Suivant</button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div class="col-lg-4 d-grid gap-3 align-content-start">
        <div v-for="g in galeries" :key="g.titre" class="card">
          <div class="card-header fw-semibold">{{ g.titre }}</div>
          <div class="card-body">
            <div class="row g-2">
              <template v-if="g.items.length">
                <div v-for="(p, n) in g.items" :key="p.url + n" class="col-4">
                  <a :href="p.url" target="_blank" rel="noopener" :title="p.legende">
                    <div class="ratio ratio-1x1 rounded overflow-hidden">
                      <img :src="p.url" :alt="`Photo ${n + 1} de ${taxon?.scientificName ?? 'ce taxon'}`" loading="lazy" style="object-fit: cover" />
                    </div>
                  </a>
                </div>
              </template>
              <template v-else>
                <div v-for="n in 3" :key="n" class="col-4">
                  <div class="ratio ratio-1x1 bg-body-secondary rounded">
                    <div class="d-flex align-items-center justify-content-center text-body-secondary">
                      <i class="bi bi-image fs-3"></i>
                    </div>
                  </div>
                </div>
              </template>
            </div>
          </div>
        </div>

        <div class="card">
          <div class="card-header fw-semibold">Mesures</div>
          <div class="card-body">
            <div class="table-responsive">
              <table class="table table-hover align-middle mb-0">
                <thead>
                  <tr>
                    <th scope="col">Type</th>
                    <th scope="col">Min</th>
                    <th scope="col">Max</th>
                    <th scope="col">Unité</th>
                    <th scope="col">Nb</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-if="mesuresResume.length === 0">
                    <td colspan="5" class="text-center text-body-secondary py-3">Aucune mesure pour ce taxon.</td>
                  </tr>
                  <tr v-for="m in mesuresResume" :key="m.key">
                    <td>{{ m.type }}</td>
                    <td>{{ formatNombre(m.min) }}</td>
                    <td>{{ formatNombre(m.max) }}</td>
                    <td>{{ m.unite || '-' }}</td>
                    <td>{{ m.nb }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="d-flex flex-wrap gap-2">
      <a class="btn btn-outline-secondary" href="#" data-demo>Modifier la fiche (chercheur principal)</a>
    </div>
  </main>
</template>