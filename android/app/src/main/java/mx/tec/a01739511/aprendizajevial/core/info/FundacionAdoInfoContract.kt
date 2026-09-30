package mx.tec.a01739511.aprendizajevial.core.info

enum class ExternalLinkLaunchStatus {
    OPENED,
    BROWSER_UNAVAILABLE
}

data class ExternalLinkLaunchResult(
    val status: ExternalLinkLaunchStatus,
    val url: String,
    val visibleMessage: String? = null
)

/** Public behavior shared by the informational popup and its platform adapter. */
object FundacionAdoInfoContract {
    const val CANONICAL_URL = "https://www.fundacionado.org/"
    const val BROWSER_UNAVAILABLE_MESSAGE =
        "No hay un navegador disponible para abrir el sitio de Fundación ADO."

    fun openCanonicalLink(launch: (String) -> Boolean): ExternalLinkLaunchResult {
        return if (launch(CANONICAL_URL)) {
            ExternalLinkLaunchResult(
                status = ExternalLinkLaunchStatus.OPENED,
                url = CANONICAL_URL
            )
        } else {
            ExternalLinkLaunchResult(
                status = ExternalLinkLaunchStatus.BROWSER_UNAVAILABLE,
                url = CANONICAL_URL,
                visibleMessage = BROWSER_UNAVAILABLE_MESSAGE
            )
        }
    }
}
