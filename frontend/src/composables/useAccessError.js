import { useRouter } from 'vue-router'

const PAGES_ERREUR = {
    403: '/erreurs/acces-refuse',
    404: '/erreurs/page-introuvable'
}

function statutDe(e) {
    const direct = Number(e?.status ?? e?.response?.status)
    if (direct) return direct

    // api.js lève "API error 404: ..."
    const m = /API error (\d{3})/.exec(e?.message ?? '')
    return m ? Number(m[1]) : null
}

export function useAccessError() {
    const router = useRouter()

    // Retourne true si l'erreur a été gérée par une redirection
    function gererAcces(e) {
        const page = PAGES_ERREUR[statutDe(e)]
        if (!page) return false

        router.replace(page)
        return true
    }

    return { gererAcces }
}