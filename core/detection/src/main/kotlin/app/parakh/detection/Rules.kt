package app.parakh.detection

import app.parakh.detection.SignalCategory.CREDENTIALS
import app.parakh.detection.SignalCategory.IMPERSONATION
import app.parakh.detection.SignalCategory.INSTALL
import app.parakh.detection.SignalCategory.LINK
import app.parakh.detection.SignalCategory.MONEY
import app.parakh.detection.SignalCategory.PRESSURE

/** What a rule sees: the original input plus the normalized text and links extracted from it. */
class ScanContext internal constructor(
    val input: ScanInput,
    val text: String,
    internal val links: List<Link>,
)

/** A rule inspects one message and returns zero or more signals. Rules must be pure and fast. */
fun interface Rule {
    fun evaluate(context: ScanContext): List<Signal>
}

/**
 * The India-focused starter rule set. Weights are hand-tuned starting points: 25+ is "be careful",
 * 55+ is "likely a scam". Re-tune them against the labeled corpus, not by feel.
 *
 * Latin-script phrases cover English and Hinglish; Devanagari phrases cover Hindi.
 * Add a language by adding phrases here, plus tests, plus a strings file in the app.
 */
object DefaultRules {

    val all: List<Rule> by lazy {
        listOf(
            phraseRule(SignalId.URGENCY, PRESSURE, 15, Lexicon.urgency),
            phraseRule(SignalId.PRIZE_REWARD, MONEY, 25, Lexicon.prize),
            phraseRule(SignalId.UPFRONT_FEE, MONEY, 30, Lexicon.upfrontFee),
            phraseRule(SignalId.DIGITAL_ARREST, IMPERSONATION, 45, Lexicon.digitalArrest),
            phraseRule(SignalId.REMOTE_ACCESS_APP, INSTALL, 55, Lexicon.remoteAccess),
            kycRule,
            credentialRequestRule,
            upiPinToReceiveRule,
            apkRule,
            authorityThreatRule,
            jobTaskRule,
            deliveryPretextRule,
            linkRule,
            senderMismatchRule,
        )
    }

    private fun phraseRule(id: String, category: SignalCategory, weight: Int, phrases: PhraseSet) =
        Rule { ctx -> if (phrases.matches(ctx.text)) listOf(Signal(id, category, weight)) else emptyList() }

    private val kycRule = Rule { ctx ->
        if (Lexicon.kycPatterns.any { it.containsMatchIn(ctx.text) }) {
            listOf(Signal(SignalId.KYC_UPDATE, IMPERSONATION, 25))
        } else {
            emptyList()
        }
    }

    // "share/send your OTP" is a request; "do not share your OTP" is the bank's own warning.
    private val credentialRequestRule = Rule { ctx ->
        val requested = Lexicon.credentialRequestPatterns.any { pattern ->
            pattern.findAll(ctx.text).any { !hasSafeContext(ctx.text, it) }
        }
        if (requested) listOf(Signal(SignalId.ASKS_CREDENTIALS, CREDENTIALS, 40)) else emptyList()
    }

    private val upiPinToReceiveRule = Rule { ctx ->
        val trap = Lexicon.upiPinToReceivePatterns.any { pattern ->
            pattern.findAll(ctx.text).any { !hasSafeContext(ctx.text, it) }
        }
        if (trap) listOf(Signal(SignalId.UPI_PIN_TO_RECEIVE, MONEY, 40)) else emptyList()
    }

    private val apkRule = Rule { ctx ->
        if (Lexicon.apkPattern.containsMatchIn(ctx.text)) listOf(Signal(SignalId.APK_INSTALL, INSTALL, 55)) else emptyList()
    }

    private val authorityThreatRule = Rule { ctx ->
        if (Lexicon.authority.matches(ctx.text) && Lexicon.threat.matches(ctx.text)) {
            listOf(Signal(SignalId.AUTHORITY_THREAT, IMPERSONATION, 30))
        } else {
            emptyList()
        }
    }

    private val jobTaskRule = Rule { ctx ->
        if (Lexicon.jobOffer.matches(ctx.text) && Lexicon.chatChannel.matches(ctx.text)) {
            listOf(Signal(SignalId.JOB_TASK_SCAM, MONEY, 30))
        } else {
            emptyList()
        }
    }

    private val deliveryPretextRule = Rule { ctx ->
        if (Lexicon.deliveryNoun.matches(ctx.text) && Lexicon.deliveryProblem.matches(ctx.text)) {
            listOf(Signal(SignalId.DELIVERY_PRETEXT, PRESSURE, 15))
        } else {
            emptyList()
        }
    }

    private val linkRule = Rule { ctx ->
        val links = ctx.links
        buildList {
            if (links.any(Brands::isLookalike)) add(Signal(SignalId.LOOKALIKE_DOMAIN, LINK, 45))
            if (links.any { it.host in Lexicon.shorteners }) add(Signal(SignalId.SHORTENED_LINK, LINK, 20))
            if (links.any { Domains.isIpAddress(it.host) }) add(Signal(SignalId.RAW_IP_LINK, LINK, 30))
            if (links.any { link -> link.host.split('.').any { it.startsWith("xn--") } }) {
                add(Signal(SignalId.PUNYCODE_LINK, LINK, 30))
            }
            if (links.any { Domains.tld(it.host) in Lexicon.riskyTlds }) add(Signal(SignalId.RISKY_TLD, LINK, 10))
        }
    }

    // Only meaningful when the channel exposes a sender (SMS inbox, notifications).
    // Real banks send from registered alphanumeric headers like "VM-HDFCBK", not from a mobile number.
    private val senderMismatchRule = Rule { ctx ->
        val sender = ctx.input.sender?.filter { it.isDigit() || it == '+' }.orEmpty()
        val fromMobileNumber = Lexicon.indianMobile.matches(sender)
        val claimsInstitution = Lexicon.accountTalk.matches(ctx.text) ||
            Brands.tokens.any { token -> Regex("(?<![a-z0-9])${Regex.escape(token)}").containsMatchIn(ctx.text) }
        if (fromMobileNumber && claimsInstitution) {
            listOf(Signal(SignalId.SENDER_MISMATCH, IMPERSONATION, 20))
        } else {
            emptyList()
        }
    }
}

internal object Lexicon {
    val urgency = PhraseSet(
        listOf(
            "immediately", "urgent", "urgently", "last warning", "final notice", "act now",
            "within 24 hours", "within 2 hours", "expires today", "will be blocked", "will be suspended",
            "will be deactivated", "will be disconnected", "will be closed",
            "turant", "jaldi se", "band ho jayega", "block ho jayega", "24 ghante", "aaj hi",
            "तुरंत", "जल्दी", "24 घंटे", "बंद हो जाएगा", "ब्लॉक हो जाएगा", "आज ही",
        ),
    )

    val prize = PhraseSet(
        listOf(
            "you have won", "you've won", "you are the winner", "lucky draw", "lottery", "kbc",
            "claim your reward", "claim your prize", "reward points will expire", "reward points expire",
            "लॉटरी", "आपने जीता", "इनाम जीता", "कौन बनेगा करोड़पति", "पुरस्कार जीता",
        ),
    )

    val upfrontFee = PhraseSet(
        listOf(
            "processing fee", "registration fee", "refundable deposit", "security deposit", "clearance fee",
            "customs fee", "customs duty", "release fee", "fee to claim", "gst to release",
            "प्रोसेसिंग फीस", "रजिस्ट्रेशन फीस", "सिक्योरिटी डिपॉजिट", "कस्टम शुल्क",
        ),
    )

    val digitalArrest = PhraseSet(listOf("digital arrest", "डिजिटल अरेस्ट", "डिजिटल गिरफ्तारी"))

    val remoteAccess = PhraseSet(
        listOf("anydesk", "teamviewer", "quicksupport", "rustdesk", "alpemix", "ammyy", "एनीडेस्क", "टीमव्यूअर"),
    )

    val authority = PhraseSet(
        listOf(
            "cbi", "customs", "narcotics", "police", "trai", "enforcement directorate", "income tax department",
            "cyber crime", "cybercrime", "crime branch",
            "सीबीआई", "पुलिस", "कस्टम", "नारकोटिक्स", "ट्राई", "साइबर क्राइम",
        ),
    )

    val threat = PhraseSet(
        listOf(
            "arrest", "warrant", "illegal", "seized", "case registered", "legal action", "money laundering",
            "गिरफ्तार", "वारंट", "अवैध", "मुकदमा", "कानूनी कार्रवाई", "जब्त",
        ),
    )

    val jobOffer = PhraseSet(
        listOf(
            "work from home", "part time job", "part-time job", "daily income", "daily earning", "earn daily",
            "earn rs", "earn up to", "like and earn", "video like",
            "घर बैठे कमाएं", "घर बैठे कमाई", "पार्ट टाइम जॉब", "पार्ट-टाइम जॉब",
        ),
    )

    val chatChannel = PhraseSet(
        listOf("telegram", "whatsapp", "t.me", "wa.me", "join our group", "व्हाट्सएप", "टेलीग्राम"),
    )

    val deliveryNoun = PhraseSet(
        listOf("parcel", "package", "courier", "delivery", "shipment", "consignment", "पार्सल", "कूरियर"),
    )

    val deliveryProblem = PhraseSet(
        listOf(
            "on hold", "held", "undelivered", "delivery failed", "failed delivery", "unable to deliver",
            "reschedule", "address", "customs", "incomplete", "confirm your", "returned",
        ),
    )

    val accountTalk = PhraseSet(listOf("your account", "your bank", "your card", "your kyc", "आपका खाता"))

    val kycPatterns = listOf(
        Regex("""(update|complete|verify|submit|renew|link)\s+(your\s+)?(e-?kyc|re-?kyc|kyc|pan|aadhaar|aadhar)\b"""),
        Regex(
            """\b(e-?kyc|re-?kyc|kyc|pan|aadhaar|aadhar)\s+(is\s+|has\s+|will\s+)?""" +
                """(pending|expired|expiring|expire|incomplete|invalid|not\s+updated|suspended|blocked)""",
        ),
        Regex("""(केवाईसी|kyc)\s*(अपडेट|वेरिफाई|पूरा|समाप्त|एक्सपायर)"""),
    )

    val credentialRequestPatterns = listOf(
        Regex(
            """(share|send|tell|give|forward|provide|reply\s+with|read\s+out)\s+(me\s+)?(your\s+|the\s+|ur\s+)?""" +
                """(otp|pin|cvv|password|passcode|card\s+number)\b""",
        ),
        Regex("""\b(otp|pin|cvv)\s+(bata|batao|bataiye|bhej|bhejo|bhejiye|share\s+kar)"""),
        Regex("""(ओटीपी|पिन|सीवीवी)\s*(बताएं|बताइए|बताओ|भेजें|भेजिए|साझा\s+करें)"""),
    )

    val upiPinToReceivePatterns = listOf(
        Regex("""(receive|credit|collect|claim|refund)[^.]{0,60}\b(upi\s+)?pin\b"""),
        Regex("""\b(upi\s+)?pin\b[^.]{0,60}(receive|credit|collect|claim|refund)"""),
    )

    val apkPattern = Regex("""\.apk\b""")

    val indianMobile = Regex("""^(\+?91)?[6-9]\d{9}$""")

    val shorteners = setOf(
        "bit.ly", "tinyurl.com", "t.co", "cutt.ly", "rb.gy", "is.gd", "shorturl.at", "goo.gl",
        "ow.ly", "rebrand.ly", "tiny.cc", "s.id", "v.gd", "t.ly",
    )

    val riskyTlds = setOf("xyz", "top", "click", "icu", "vip", "cc", "buzz", "work", "rest", "cfd", "sbs", "lol", "link")
}
