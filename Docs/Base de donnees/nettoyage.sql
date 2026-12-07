
BEGIN;

-- ==========================================
-- 1. SUPPRESSION DES DONNÉES DE COLLABORATION
-- ==========================================

TRUNCATE TABLE
    Occurrence_Agent,
    Agent_Recherche,
    identification_reference,
    event_reference,
    occurrence_material_entity,
    organism_interaction,
    measurement_or_fact,
    Media,
    identification,
    Occurrence,
    NucleotideAnalysis,
    valeur,
    ligne,
    tableau_personnalise,
    Event,
    Media_recherche,
    Dataset,
    Agent,
    MaterialEntity,
    MolecularProtocol,
    Protocol,
    bibliographic_resource,
    NucleotideSequence,
    Taxon,
    Location,
    Licence,
    recherche,
    geological_context,
    Organism,
    Attribut,
    notification,
    measurementType,
    measurementUnit,
    taxonRank,
    organismInteractionType,
    materialEntityType,
    materialEntityCategory,
    protocolType,
    Province,
    Pays
RESTART IDENTITY CASCADE;

COMMIT;
