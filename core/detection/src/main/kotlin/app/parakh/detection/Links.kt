package app.parakh.detection

import java.util.Locale

internal data class Link(val host: String, val registrableDomain: String, val path: String)

internal object Links {
    private val CANDIDATE = Regex(
        """(?i)(?:https?://|www\.)[^\s<>"']+|""" +
            """\b(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+""" +
            """(?:com|in|net|org|xyz|top|click|info|online|site|live|vip|icu|cc|link|me|ly|gl|to|app|co|io|""" +
            """bz|ws|apk|buzz|work|rest|cfd|sbs|lol|sbi)\b(?:/[^\s<>"']*)?""",
    )

    fun extract(text: String): List<Link> =
        CANDIDATE.findAll(text).mapNotNull { parse(it.value) }.distinct().toList()

    private fun parse(raw: String): Link? {
        val trimmed = raw.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}')
        val withoutScheme = trimmed.substringAfter("://", trimmed)
        val authority = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val path = withoutScheme.removePrefix(authority)
        val host = authority.substringAfterLast('@').substringBefore(':').trim('.').lowercase(Locale.ROOT)
        if (host.isEmpty() || !host.contains('.')) return null
        return Link(host, Domains.registrable(host), path)
    }
}

internal object Domains {
    // Second-level labels used under two-letter ccTLDs (co.in, gov.in, ac.in ...).
    private val SECOND_LEVEL = setOf("co", "com", "org", "net", "gov", "ac", "nic", "edu", "res")
    private val IPV4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

    /** Approximation of the registrable domain without a Public Suffix List; swap in a PSL when needed. */
    fun registrable(host: String): String {
        val labels = host.split('.')
        if (labels.size <= 2) return host
        val last = labels.last()
        val second = labels[labels.size - 2]
        val take = if (last.length == 2 && second in SECOND_LEVEL) 3 else 2
        return labels.takeLast(take).joinToString(".")
    }

    fun tld(host: String): String = host.substringAfterLast('.')

    fun isIpAddress(host: String): Boolean = IPV4.matches(host)

    /** India's government namespaces are only issued to government bodies. */
    fun isGovernment(host: String): Boolean = host.endsWith(".gov.in") || host.endsWith(".nic.in")
}

/**
 * Seed list of brands scammers imitate in India, with their genuine registrable domains.
 * This is data, not logic: move it to a signed, server-updatable file before launch and grow it
 * from reported scams. An incomplete genuine list causes false alarms, so keep it conservative.
 */
internal object Brands {
    private val GENUINE: Map<String, Set<String>> = mapOf(
        "sbi" to setOf("sbi.co.in", "onlinesbi.sbi", "onlinesbi.com", "sbicard.com", "sbilife.co.in", "sbimf.com"),
        "hdfc" to setOf("hdfcbank.com", "hdfc.com", "hdfclife.com", "hdfcergo.com", "hdfcsec.com", "hdfcfund.com"),
        "icici" to setOf("icicibank.com", "icicilombard.com", "iciciprulife.com", "icicidirect.com", "icicipruamc.com"),
        "axisbank" to setOf("axisbank.com"),
        "kotak" to setOf("kotak.com", "kotaksecurities.com"),
        "paytm" to setOf("paytm.com", "paytmbank.com"),
        "phonepe" to setOf("phonepe.com"),
        "pnb" to setOf("pnbindia.in", "netpnb.com"),
        "irctc" to setOf("irctc.co.in", "irctctourism.com"),
        "npci" to setOf("npci.org.in"),
        "uidai" to emptySet(), // genuine domains are *.gov.in, handled by Domains.isGovernment
        "epfo" to emptySet(),
        "incometax" to emptySet(),
        "parivahan" to emptySet(),
        "echallan" to emptySet(),
        "digilocker" to emptySet(),
        "fedex" to setOf("fedex.com"),
        "bluedart" to setOf("bluedart.com"),
        "dhl" to setOf("dhl.com"),
        "amazon" to setOf("amazon.in", "amazon.com", "amazonaws.com"),
        "flipkart" to setOf("flipkart.com"),
        "jio" to setOf("jio.com", "jiomart.com", "jiocinema.com", "jiosaavn.com"),
        "airtel" to setOf("airtel.in", "airtel.com"),
    )

    val tokens: Set<String> = GENUINE.keys

    /** True when the link's host names a known brand but is not one of that brand's real domains. */
    fun isLookalike(link: Link): Boolean {
        if (Domains.isGovernment(link.host)) return false
        val labels = link.host.split('.', '-')
        return GENUINE.any { (token, genuine) ->
            labels.any { label -> labelNamesBrand(label, token) } && link.registrableDomain !in genuine
        }
    }

    // Short tokens must start the label ("sbikyc"); longer ones may also end it ("mysbi" is too loose, "myaxisbank" is not).
    private fun labelNamesBrand(label: String, token: String): Boolean =
        label == token || label.startsWith(token) || (token.length >= 4 && label.endsWith(token))
}
