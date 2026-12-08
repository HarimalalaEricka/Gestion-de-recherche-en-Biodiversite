
<script setup>
import { usePage } from '../../composables/usePage'
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getItemById, getItems } from '../../services/api'
import { useAccessError } from '../../composables/useAccessError'

usePage()
const { gererAcces } = useAccessError()
const route = useRoute()
const idOccurrence = Number(route.params.idOccurrence)

const occurrence = ref(null)
const identifications = ref([])
const medias = ref([])
const mesures = ref([])
const references = ref([])
const materiels = ref([])
const analyses = ref([])
const interactions = ref([])
const contextesGeo = ref([])

const TYPES_REF = {
    BOOK: 'Livre',
    JOURNAL_ARTICLE: 'Article de revue',
    WEBSITE: 'Site web',
    REPORT: 'Rapport',
    THESIS: 'Thèse',
    CONFERENCE_PAPER: 'Communication',
    DATASET: 'Jeu de données',
    OTHER: 'Autre'
}

// Galerie
const mediaPosition = ref(0)

const nextMedias = () => {
    if (mediaPosition.value < medias.value.length - 3) {
        mediaPosition.value++
    }
}

const previousMedias = () => {
    if (mediaPosition.value > 0) {
        mediaPosition.value--
    }
}

const formatDate = (d) =>
    (d ? new Date(d).toLocaleDateString('fr-FR') : '-')

async function liste(endpoint, filtres, sort) {
    try {
        const { items } = await getItems(
            endpoint,
            filtres,
            { page: 1, perPage: 100, ...(sort && { sort }) }
        )
        return items
    } catch (e) {
        console.error(`Erreur ${endpoint} :`, e)
        return []
    }
}

async function fetchComplements(idEvent) {
    const [refEvent, refIdent, adn] = await Promise.all([
        liste('event-references', { 'event.eventID': idEvent }),
        liste('identification-references', {
            'identification.occurrence.occurrenceID': idOccurrence
        }),
        liste('nucleotide-analysiss', { 'event.eventID': idEvent })
    ])

    const inter = await liste('organism-interactions', {
        'event.eventID': idEvent
    })

    references.value = [...new Map(
        [...refEvent, ...refIdent]
            .map(l => l.bibliographicResource ?? l.reference)
            .filter(Boolean)
            .map(r => [r.referenceID, r])
    ).values()]

    analyses.value = adn

    // Garde les interactions où cette occurrence est la source ou la cible
    interactions.value = inter.filter(i =>
        Object.values(i).some(v => v?.occurrenceID === idOccurrence)
    )
}

const texte = (v) =>
    (v === null || v === undefined || v === '' ? '-' : v)

// Compléments
const blocs = computed(() => [
    {
        titre: 'Contexte géologique',
        icone: 'bi-layers',
        lignes: contextesGeo.value.map(c => [
            ['Groupe', c.group],
            ['Formation', c.formation],
            ['Membre', c.member],
            ['Couche', c.bed],
            ['Période la plus ancienne', c.earliestPeriodOrLowestSystem],
            ['Période la plus récente', c.latestPeriodOrHighestSystem],
            ['Étage le plus ancien', c.earliestAgeOrLowestStage],
            ['Étage le plus récent', c.latestAgeOrHighestStage]
        ])
    },
    {
        titre: 'Interactions entre organismes',
        icone: 'bi-arrow-left-right',
        lignes: interactions.value.map(i => [
            ['Type', i.organismInteractionType?.type],
            ['Description', i.description]
        ])
    },
    {
        titre: 'Matériel / collection',
        icone: 'bi-box-seam',
        lignes: materiels.value.map(m => [
            ['Institution', m.institutionCode],
            ['Collection', m.collectionCode],
            ['N° de catalogue', m.catalogNumber],
            ['Catégorie', m.materialEntityCategory?.category],
            ['Type', m.materialEntityType?.type],
            ['Préparations', m.preparations],
            ['Disposition', m.disposition],
            ['Remarques', m.materialEntityRemarks]
        ])
    },
    {
        titre: "Analyses ADN de l'événement",
        icone: 'bi-eyedropper',
        lignes: analyses.value.map(a => [
            ['Protocole', a.molecularProtocol?.protocol?.protocolName],
            ["Type d'essai", a.molecularProtocol?.assayType],
            ['Séquence', a.nucleotideSequence?.sequence],
            ['Lectures', a.readCount ?? a.readCount_],
            ['Total des lectures', a.totalReadCount ?? a.totalReadCount_]
        ])
    },
    {
        titre: 'Bibliographie et ressources',
        icone: 'bi-journal-text',
        lignes: references.value.map(r => [
            ['Type', TYPES_REF[r.referenceType] ?? r.referenceType],
            ['Référence', r.reference],
            ['Remarques', r.referenceRemarks]
        ])
    }
])

onMounted(async () => {
    const parOccurrence = {
        'occurrence.occurrenceID': idOccurrence
    }

    // L'occurrence d'abord : si l'accès est refusé, on s'arrête là
    try {
        occurrence.value = await getItemById(
            'occurrences',
            idOccurrence
        )
    } catch (e) {
        if (gererAcces(e)) return
        console.error("Erreur lors du chargement de l'occurrence :", e)
        return
    }

    liste('identifications', parOccurrence, 'dateIdentified,desc')
        .then(v => { identifications.value = v })

    liste('medias', parOccurrence, 'mediaID,asc')
        .then(v => { medias.value = v })

    liste('measurement-or-facts', parOccurrence, 'measurementDeterminedDate,asc')
        .then(v => { mesures.value = v })

    // Compléments de l'occurrence
    liste('geological-contexts', parOccurrence)
        .then(v => { contextesGeo.value = v })

    liste('occurrence-material-entitys', parOccurrence)
        .then(v => {
            materiels.value = v.map(l => l.materialEntity).filter(Boolean)
        })

    const idEvent = occurrence.value?.event?.eventID

    if (idEvent) {
        fetchComplements(idEvent)
    }
})
</script>

<template>
    <main id="content" class="p-4 d-grid gap-4 align-content-start">

        <!-- Fil d'Ariane -->
        <nav class="page-breadcrumb breadcrumb" aria-label="Fil d'Ariane">
            <ol class="breadcrumb mb-0">
                <li class="breadcrumb-item">
                    <router-link to="/accueil">Accueil</router-link>
                </li>
                <li class="breadcrumb-item active" aria-current="page">
                    Détail d'une observation
                </li>
            </ol>
        </nav>

        <!-- Titre -->
        <div>
            <h1 class="h3 mb-0">
                {{ occurrence?.organism?.organismName }}
            </h1>
            <p class="text-body-secondary mb-0">
                Observation n° {{ idOccurrence }}
            </p>
        </div>

        <div class="row g-4">

            <!-- Colonne gauche -->
            <div class="col-lg-4 d-grid gap-3 align-content-start">

                <!-- Événement -->
                <div class="card">
                    <div class="card-header fw-semibold">
                        Événement
                    </div>
                    <div class="card-body">
                        <ul class="list-unstyled mb-0 d-grid gap-1">
                            <li>
                                <span class="text-body-secondary">Date :</span>
                                {{ formatDate(occurrence?.event?.eventDate) }}
                            </li>
                            <li>
                                <span class="text-body-secondary">Recherche :</span>
                                {{ occurrence?.event?.dataset?.recherche?.sujet || '-' }}
                            </li>
                            <li>
                                <span class="text-body-secondary">Dataset :</span>
                                {{ occurrence?.event?.dataset?.datasetName || '-' }}
                            </li>
                            <li>
                                <span class="text-body-secondary">Protocole :</span>
                                {{ occurrence?.event?.protocol?.protocolName || '-' }}
                            </li>
                        </ul>
                    </div>
                </div>

                <!-- Lieu -->
                <div class="card">
                    <div class="card-header fw-semibold">
                        Lieu
                    </div>
                    <div class="card-body">
                        <ul class="list-unstyled mb-0 d-grid gap-1">
                            <li>
                                <span class="text-body-secondary">Pays :</span>
                                {{ occurrence?.event?.location?.province?.pays?.pays || '-' }}
                            </li>
                            <li>
                                <span class="text-body-secondary">Province :</span>
                                {{ occurrence?.event?.location?.province?.province || '-' }}
                            </li>
                            <li>
                                <span class="text-body-secondary">Commune :</span>
                                {{ occurrence?.event?.location?.municipality || '-' }}
                            </li>
                            <li>
                                <span class="text-body-secondary">Coordonnées :</span>
                                {{ occurrence?.event?.location?.decimalLatitude ?? '-' }} ;
                                {{ occurrence?.event?.location?.decimalLongitude ?? '-' }}
                            </li>
                        </ul>
                    </div>
                </div>

                <!-- Organisme -->
                <div class="card">
                    <div class="card-header fw-semibold">
                        Organisme et observation
                    </div>
                    <div class="card-body">
                        <ul class="list-unstyled mb-0 d-grid gap-1">
                            <li>
                                <span class="text-body-secondary">Portée :</span>
                                {{ occurrence?.organism?.organismScope || '-' }}
                            </li>
                            <li>
                                <span class="text-body-secondary">Détection :</span>
                                {{ occurrence?.occurrenceStatus || '-' }}
                            </li>
                            <li>
                                <span class="text-body-secondary">Type de donnée :</span>
                                {{ occurrence?.basisOfRecord || '-' }}
                            </li>
                            <li>
                                <span class="text-body-secondary">Nombre :</span>
                                {{ occurrence?.individualCount ?? '-' }}
                            </li>
                        </ul>
                    </div>
                </div>
                <!-- Compléments : affichage compact en accordéon -->
        <section class="d-grid gap-3">
            <h2 class="h5 mb-0">Compléments</h2>

            <div class="accordion" id="complementsAccordion">

                <div
                    v-for="(b, index) in blocs"
                    :key="b.titre"
                    class="accordion-item"
                >
                    <h3 class="accordion-header">
                        <button
                            class="accordion-button collapsed py-3"
                            type="button"
                            data-bs-toggle="collapse"
                            :data-bs-target="`#complement-${index}`"
                            aria-expanded="false"
                            :aria-controls="`complement-${index}`"
                        >
                            <i class="bi me-2" :class="b.icone"></i>

                            <span class="fw-semibold">
                                {{ b.titre }}
                            </span>

                            <span class="badge bg-secondary ms-auto me-3">
                                {{ b.lignes.length }}
                            </span>
                        </button>
                    </h3>

                    <div
                        :id="`complement-${index}`"
                        class="accordion-collapse collapse"
                        data-bs-parent="#complementsAccordion"
                    >
                        <div class="accordion-body p-0">

                            <div
                                v-if="!b.lignes.length"
                                class="p-3 text-body-secondary"
                            >
                                Aucune donnée disponible.
                            </div>

                            <div
                                v-for="(ligne, n) in b.lignes"
                                :key="n"
                                class="complement-ligne p-3 border-bottom"
                            >
                                <dl class="row mb-0 g-2">
                                    <template
                                        v-for="[label, valeur] in ligne"
                                        :key="label"
                                    >
                                        <dt class="col-sm-4 fw-normal text-body-secondary">
                                            {{ label }}
                                        </dt>

                                        <dd class="col-sm-8 mb-0 text-break">
                                            {{ texte(valeur) }}
                                        </dd>
                                    </template>
                                </dl>
                            </div>
                        </div>
                    </div>
                </div>

            </div>
        </section>
            </div>

            <!-- Colonne droite -->
            <div class="col-lg-8 d-grid gap-3 align-content-start">

                <!-- Identifications -->
                <div class="card">
                    <div class="card-header fw-semibold">
                        Identifications
                    </div>
                    <div class="card-body py-2">
                        <input
                            type="search"
                            form="nf"
                            class="form-control form-control-sm table-filter"
                            placeholder="Filtrer..."
                            aria-label="Filtrer"
                        >
                    </div>
                    <div class="table-responsive">
                        <table class="table table-hover align-middle mb-0" data-table>
                            <thead>
                                <tr>
                                    <th scope="col">Taxon</th>
                                    <th scope="col">Date</th>
                                    <th scope="col">Identifié par</th>
                                    <th scope="col">Qualificatif</th>
                                    <th scope="col">Acceptée</th>
                                    <th scope="col"></th>
                                </tr>
                            </thead>
                            <tbody>
                                <tr v-if="!identifications.length">
                                    <td colspan="6" class="text-center text-body-secondary">
                                        Aucune identification trouvée
                                    </td>
                                </tr>
                                <tr
                                    v-for="i in identifications"
                                    :key="i.identificationID"
                                >
                                    <td>{{ i.taxon?.scientificName || '-' }}</td>
                                    <td>{{ formatDate(i.dateIdentified) }}</td>
                                    <td>{{ i.agent?.utilisateurId || '-' }}</td>
                                    <td>{{ i.identificationQualifier || '-' }}</td>
                                    <td>
                                        {{ i.isAcceptedIdentification === true ? 'Oui' : 'Non' }}
                                    </td>
                                    <td>
                                        <router-link
                                            v-if="i.taxon?.taxonID"
                                            class="btn btn-sm btn-outline-primary"
                                            :to="`/partage/fiche-taxon/${i.taxon.taxonID}`"
                                        >
                                            Fiche Taxon
                                        </router-link>
                                    </td>
                                </tr>
                            </tbody>
                        </table>
                    </div>
                </div>

                <!-- Mesures -->
                <div class="card">
                    <div class="card-header fw-semibold">
                        Mesures
                    </div>
                    <div class="card-body py-2">
                        <input
                            type="search"
                            form="nf"
                            class="form-control form-control-sm table-filter"
                            placeholder="Filtrer..."
                            aria-label="Filtrer"
                        >
                    </div>
                    <div class="table-responsive">
                        <table class="table table-hover align-middle mb-0" data-table>
                            <thead>
                                <tr>
                                    <th scope="col">Type</th>
                                    <th scope="col">Valeur</th>
                                    <th scope="col">Unité</th>
                                    <th scope="col">Méthode</th>
                                    <th scope="col">Précision</th>
                                    <th scope="col">Date</th>
                                </tr>
                            </thead>
                            <tbody>
                                <tr v-if="!mesures.length">
                                    <td colspan="6" class="text-center text-body-secondary">
                                        Aucune mesure trouvée
                                    </td>
                                </tr>
                                <tr
                                    v-for="m in mesures"
                                    :key="m.measurementOrFactID"
                                >
                                    <td>{{ m.measurementType?.measurementType ?? '-' }}</td>
                                    <td>{{ m.measurementValue ?? '-' }}</td>
                                    <td>{{ m.measurementUnit?.measurementUnit ?? '-' }}</td>
                                    <td>{{ m.measurementMethod ?? '—' }}</td>
                                    <td>{{ m.measurementAccuracy ?? '—' }}</td>
                                    <td>{{ formatDate(m.measurementDeterminedDate) }}</td>
                                </tr>
                            </tbody>
                        </table>
                    </div>
                </div>

                <!-- Médias -->
                <div class="card">
                    <div class="card-header fw-semibold d-flex justify-content-between align-items-center">
                        <span>Médias</span>
                        <span class="badge bg-secondary">{{ medias.length }}</span>
                    </div>
                    <div class="card-body">
                        <div
                            v-if="!medias.length"
                            class="text-center text-body-secondary py-4"
                        >
                            <i class="bi bi-images fs-2 d-block mb-2"></i>
                            Aucun média associé à cette observation.
                        </div>

                        <div v-else class="position-relative">
                            <div class="media-gallery">
                                <div
                                    v-for="media in medias.slice(mediaPosition, mediaPosition + 3)"
                                    :key="media.mediaID"
                                    class="media-item"
                                >
                                    <a
                                        v-if="media.typeMedia === 'IMAGE'"
                                        :href="media.accessURI"
                                        target="_blank"
                                        rel="noopener noreferrer"
                                        class="media-preview"
                                        :title="media.caption || 'Voir le média en taille réelle'"
                                    >
                                        <img
                                            :src="media.accessURI"
                                            :alt="media.caption || 'Média de l’observation'"
                                            loading="lazy"
                                        >
                                    </a>

                                    <video
                                        v-else-if="media.typeMedia === 'VIDEO'"
                                        :src="media.accessURI"
                                        controls
                                        class="media-preview"
                                    ></video>

                                    <div
                                        v-else-if="media.typeMedia === 'AUDIO'"
                                        class="media-preview media-file"
                                    >
                                        <i class="bi bi-music-note-beamed fs-1"></i>
                                        <audio :src="media.accessURI" controls></audio>
                                    </div>

                                    <a
                                        v-else
                                        :href="media.accessURI"
                                        target="_blank"
                                        rel="noopener noreferrer"
                                        class="media-preview media-file text-decoration-none"
                                    >
                                        <i class="bi bi-file-earmark-text fs-1"></i>
                                        <span>Consulter le document</span>
                                    </a>

                                    <div
                                        v-if="media.caption"
                                        class="media-caption fw-semibold"
                                    >
                                        {{ media.caption }}
                                    </div>
                                </div>
                            </div>

                            <template v-if="medias.length > 3">
                                <button
                                    type="button"
                                    class="btn btn-light btn-sm media-arrow media-arrow-left shadow-sm"
                                    :disabled="mediaPosition === 0"
                                    aria-label="Médias précédents"
                                    @click="previousMedias"
                                >
                                    <i class="bi bi-chevron-left"></i>
                                </button>

                                <button
                                    type="button"
                                    class="btn btn-light btn-sm media-arrow media-arrow-right shadow-sm"
                                    :disabled="mediaPosition >= medias.length - 3"
                                    aria-label="Médias suivants"
                                    @click="nextMedias"
                                >
                                    <i class="bi bi-chevron-right"></i>
                                </button>
                            </template>
                        </div>

                        <div
                            v-if="medias.length > 3"
                            class="text-center text-body-secondary small mt-3"
                        >
                            {{ mediaPosition + 1 }} –
                            {{ Math.min(mediaPosition + 3, medias.length) }}
                            sur {{ medias.length }} médias
                        </div>
                    </div>
                </div>
            </div>
        </div>

        

        <!-- Exporter -->
        <div class="d-flex flex-wrap gap-2">
            <a class="btn btn-primary" href="#" data-demo>
                Exporter
            </a>
        </div>

    </main>
</template>

<style scoped>
.media-gallery {
    display: flex;
    gap: 12px;
    overflow: hidden;
}

.media-item {
    flex: 0 0 calc((100% - 24px) / 3);
    min-width: 0;
}

.media-preview {
    display: block;
    width: 100%;
    aspect-ratio: 1 / 1;
    border-radius: 8px;
    overflow: hidden;
    background: var(--bs-tertiary-bg);
}

.media-preview img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    transition: transform .2s ease;
}

.media-preview:hover img {
    transform: scale(1.05);
}

.media-file {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 12px;
    color: var(--bs-secondary-color);
    padding: 12px;
}

.media-file audio {
    width: 100%;
}

.media-caption {
    padding: 8px 2px;
    font-size: .875rem;
    overflow-wrap: anywhere;
}

.media-arrow {
    position: absolute;
    top: 35%;
    z-index: 2;
    width: 32px;
    height: 32px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 0;
}

.media-arrow-left {
    left: -12px;
}

.media-arrow-right {
    right: -12px;
}

.media-arrow:disabled {
    opacity: .35;
}

/* Compléments */
.accordion-button {
    font-size: .95rem;
}

.accordion-button:not(.collapsed) {
    background-color: var(--bs-tertiary-bg);
    color: var(--bs-body-color);
    box-shadow: none;
}

.accordion-button:focus {
    box-shadow: none;
}

.complement-ligne:last-child {
    border-bottom: 0 !important;
}

@media (max-width: 576px) {
    .media-item {
        flex: 0 0 calc((100% - 12px) / 2);
    }
}
</style>
