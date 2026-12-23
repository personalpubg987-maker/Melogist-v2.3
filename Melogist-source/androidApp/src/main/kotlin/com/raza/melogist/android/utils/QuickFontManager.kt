/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.raza.melogist.android.utils

import android.content.Context
import android.graphics.Typeface
import android.system.Os
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.raza.melogist.shared.generated.resources.Res
import com.raza.melogist.shared.generated.resources.app_font_atkinson_hyperlegible_next
import com.raza.melogist.shared.generated.resources.app_font_comic_neue
import com.raza.melogist.shared.generated.resources.app_font_google_sans
import com.raza.melogist.shared.generated.resources.app_font_lato
import com.raza.melogist.shared.generated.resources.app_font_roboto
import com.raza.melogist.shared.generated.resources.app_font_extra_montserrat
import com.raza.melogist.shared.generated.resources.app_font_extra_poppins
import com.raza.melogist.shared.generated.resources.app_font_extra_nunito
import com.raza.melogist.shared.generated.resources.app_font_extra_inter
import com.raza.melogist.shared.generated.resources.app_font_extra_raleway
import com.raza.melogist.shared.generated.resources.app_font_extra_playfair_display
import com.raza.melogist.shared.generated.resources.app_font_extra_oswald
import com.raza.melogist.shared.generated.resources.app_font_extra_rubik
import com.raza.melogist.shared.generated.resources.app_font_extra_work_sans
import com.raza.melogist.shared.generated.resources.app_font_extra_dm_sans
import com.raza.melogist.shared.generated.resources.app_font_extra_manrope
import com.raza.melogist.shared.generated.resources.app_font_extra_outfit
import com.raza.melogist.shared.generated.resources.app_font_extra_space_grotesk
import com.raza.melogist.shared.generated.resources.app_font_extra_fira_sans
import com.raza.melogist.shared.generated.resources.app_font_extra_source_sans_3
import com.raza.melogist.shared.generated.resources.app_font_extra_bitter
import com.raza.melogist.shared.generated.resources.app_font_extra_quicksand
import com.raza.melogist.shared.generated.resources.app_font_extra_josefin_sans
import com.raza.melogist.shared.generated.resources.app_font_extra_libre_baskerville
import com.raza.melogist.shared.generated.resources.app_font_extra_bebas_neue
import com.raza.melogist.shared.generated.resources.app_font_extra_lora
import com.raza.melogist.shared.generated.resources.app_font_extra_karla
import com.raza.melogist.shared.generated.resources.app_font_extra_barlow
import com.raza.melogist.shared.generated.resources.app_font_extra_mulish
import com.raza.melogist.shared.generated.resources.app_font_extra_libre_franklin
import com.raza.melogist.shared.network.sharedOkHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.Response
import org.jetbrains.compose.resources.StringResource
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

object QuickFontManager {
    const val GOOGLE_SANS_ID = "google_sans"
    const val LATO_ID = "lato"
    const val ROBOTO_ID = "roboto"
    const val COMIC_NEUE_ID = "comic_neue"
    const val ATKINSON_HYPERLEGIBLE_NEXT_ID = "atkinson_hyperlegible_next"
    const val SYSTEM_ID = "SYSTEM"
    const val CUSTOM_ID = "CUSTOM"

    private const val FONT_DIRECTORY = "fonts"
    private const val MAX_FONT_BYTES = 20L * 1024L * 1024L

    data class QuickFont(
        val id: String,
        val labelRes: StringResource,
        val regularUrl: String,
        val boldUrl: String,
        val directoryName: String = id,
        val regularFileName: String = "$id-Regular.ttf",
        val boldFileName: String = "$id-Bold.ttf",
    )

    val fonts: List<QuickFont> =
        listOf(
            QuickFont(
                GOOGLE_SANS_ID,
                Res.string.app_font_google_sans,
                regularUrl =
                    "https://fonts.gstatic.com/s/googlesans/v70/4Ua_rENHsxJlGDuGo1OIlJfC6l_24rlCK1Yo_Iqcsih3SAyH6cAwhX9RFD48TE63OOYKtrwEIKlirS7iEw.ttf",
                boldUrl =
                    "https://fonts.gstatic.com/s/googlesans/v70/4Ua_rENHsxJlGDuGo1OIlJfC6l_24rlCK1Yo_Iqcsih3SAyH6cAwhX9RFD48TE63OOYKtrzjJ6lirS7iEw.ttf",
                regularFileName = "GoogleSans-Regular.ttf",
                boldFileName = "GoogleSans-Bold.ttf",
            ),
            QuickFont(
                LATO_ID,
                Res.string.app_font_lato,
                regularUrl = "https://fonts.gstatic.com/s/lato/v25/S6uyw4BMUTPHvxk6WQev.ttf",
                boldUrl = "https://fonts.gstatic.com/s/lato/v25/S6u9w4BMUTPHh6UVew-FHi_o.ttf",
                regularFileName = "Lato-Regular.ttf",
                boldFileName = "Lato-Bold.ttf",
            ),
            QuickFont(
                ROBOTO_ID,
                Res.string.app_font_roboto,
                regularUrl = "https://fonts.gstatic.com/s/roboto/v51/KFOMCnqEu92Fr1ME7kSn66aGLdTylUAMQXC89YmC2DPNWubEbWmTgg3Wlg.ttf",
                boldUrl = "https://fonts.gstatic.com/s/roboto/v51/KFOMCnqEu92Fr1ME7kSn66aGLdTylUAMQXC89YmC2DPNWuYjammTgg3Wlg.ttf",
                regularFileName = "Roboto-Regular.ttf",
                boldFileName = "Roboto-Bold.ttf",
            ),
            QuickFont(
                COMIC_NEUE_ID,
                Res.string.app_font_comic_neue,
                regularUrl = "https://fonts.gstatic.com/s/comicneue/v9/4UaHrEJDsxBrF37olUeDx63j4JN0.ttf",
                boldUrl = "https://fonts.gstatic.com/s/comicneue/v9/4UaErEJDsxBrF37olUeD_xHMwpteKQtG.ttf",
                regularFileName = "ComicNeue-Regular.ttf",
                boldFileName = "ComicNeue-Bold.ttf",
            ),
            QuickFont(
                ATKINSON_HYPERLEGIBLE_NEXT_ID,
                Res.string.app_font_atkinson_hyperlegible_next,
                regularUrl =
                    "https://fonts.gstatic.com/s/atkinsonhyperlegiblenext/v7/NaP4cYPdHfdVxJw0IfIP0lvYFqijb-UxCtm5_wdGscKFt4tOOfV4ZmW37LQhtNl73T0.ttf",
                boldUrl =
                    "https://fonts.gstatic.com/s/atkinsonhyperlegiblenext/v7/NaP4cYPdHfdVxJw0IfIP0lvYFqijb-UxCtm5_wdGscKFt4tOOfV4ZmW3C7MhtNl73T0.ttf",
                regularFileName = "AtkinsonHyperlegibleNext-Regular.ttf",
                boldFileName = "AtkinsonHyperlegibleNext-Bold.ttf",
            ),
            QuickFont(
                "montserrat", Res.string.app_font_extra_montserrat,
                regularUrl = "https://fonts.gstatic.com/s/montserrat/v31/JTUHjIg1_i6t8kCHKm4532VJOt5-QNFgpCtr6Hw5aX8.ttf",
                boldUrl = "https://fonts.gstatic.com/s/montserrat/v31/JTUHjIg1_i6t8kCHKm4532VJOt5-QNFgpCuM73w5aX8.ttf",
            ),
            QuickFont(
                "poppins", Res.string.app_font_extra_poppins,
                regularUrl = "https://fonts.gstatic.com/s/poppins/v24/pxiEyp8kv8JHgFVrJJfedw.ttf",
                boldUrl = "https://fonts.gstatic.com/s/poppins/v24/pxiByp8kv8JHgFVrLCz7Z1xlEA.ttf",
            ),
            QuickFont(
                "nunito", Res.string.app_font_extra_nunito,
                regularUrl = "https://fonts.gstatic.com/s/nunito/v32/XRXI3I6Li01BKofiOc5wtlZ2di8HDLshdTQ3ig.ttf",
                boldUrl = "https://fonts.gstatic.com/s/nunito/v32/XRXI3I6Li01BKofiOc5wtlZ2di8HDFwmdTQ3ig.ttf",
            ),
            QuickFont(
                "inter", Res.string.app_font_extra_inter,
                regularUrl = "https://fonts.gstatic.com/s/inter/v20/UcCO3FwrK3iLTeHuS_nVMrMxCp50SjIw2boKoduKmMEVuLyfAZ9hjQ.ttf",
                boldUrl = "https://fonts.gstatic.com/s/inter/v20/UcCO3FwrK3iLTeHuS_nVMrMxCp50SjIw2boKoduKmMEVuFuYAZ9hjQ.ttf",
            ),
            QuickFont(
                "raleway", Res.string.app_font_extra_raleway,
                regularUrl = "https://fonts.gstatic.com/s/raleway/v37/1Ptxg8zYS_SKggPN4iEgvnHyvveLxVvaorCIPrQ.ttf",
                boldUrl = "https://fonts.gstatic.com/s/raleway/v37/1Ptxg8zYS_SKggPN4iEgvnHyvveLxVs9pbCIPrQ.ttf",
            ),
            QuickFont(
                "playfair_display", Res.string.app_font_extra_playfair_display,
                regularUrl = "https://fonts.gstatic.com/s/playfairdisplay/v40/nuFvD-vYSZviVYUb_rj3ij__anPXJzDwcbmjWBN2PKdFvXDXbtY.ttf",
                boldUrl = "https://fonts.gstatic.com/s/playfairdisplay/v40/nuFvD-vYSZviVYUb_rj3ij__anPXJzDwcbmjWBN2PKeiunDXbtY.ttf",
            ),
            QuickFont(
                "oswald", Res.string.app_font_extra_oswald,
                regularUrl = "https://fonts.gstatic.com/s/oswald/v57/TK3_WkUHHAIjg75cFRf3bXL8LICs1_FvsUZiYA.ttf",
                boldUrl = "https://fonts.gstatic.com/s/oswald/v57/TK3_WkUHHAIjg75cFRf3bXL8LICs1xZosUZiYA.ttf",
            ),
            QuickFont(
                "rubik", Res.string.app_font_extra_rubik,
                regularUrl = "https://fonts.gstatic.com/s/rubik/v31/iJWZBXyIfDnIV5PNhY1KTN7Z-Yh-B4iFV0Uw.ttf",
                boldUrl = "https://fonts.gstatic.com/s/rubik/v31/iJWZBXyIfDnIV5PNhY1KTN7Z-Yh-4I-FV0Uw.ttf",
            ),
            QuickFont(
                "work_sans", Res.string.app_font_extra_work_sans,
                regularUrl = "https://fonts.gstatic.com/s/worksans/v24/QGY_z_wNahGAdqQ43RhVcIgYT2Xz5u32K0nXBi8Jow.ttf",
                boldUrl = "https://fonts.gstatic.com/s/worksans/v24/QGY_z_wNahGAdqQ43RhVcIgYT2Xz5u32K67QBi8Jow.ttf",
            ),
            QuickFont(
                "dm_sans", Res.string.app_font_extra_dm_sans,
                regularUrl = "https://fonts.gstatic.com/s/dmsans/v17/rP2tp2ywxg089UriI5-g4vlH9VoD8CmcqZG40F9JadbnoEwAopxRSW3z.ttf",
                boldUrl = "https://fonts.gstatic.com/s/dmsans/v17/rP2tp2ywxg089UriI5-g4vlH9VoD8CmcqZG40F9JadbnoEwARZtRSW3z.ttf",
            ),
            QuickFont(
                "manrope", Res.string.app_font_extra_manrope,
                regularUrl = "https://fonts.gstatic.com/s/manrope/v23/xn7_YHE41ni1AdIRqAuZuw1Bx9mbZk79FN_C-bw.ttf",
                boldUrl = "https://fonts.gstatic.com/s/manrope/v23/xn7_YHE41ni1AdIRqAuZuw1Bx9mbZk4aE9_C-bw.ttf",
            ),
            QuickFont(
                "outfit", Res.string.app_font_extra_outfit,
                regularUrl = "https://fonts.gstatic.com/s/outfit/v15/QGYyz_MVcBeNP4NjuGObqx1XmO1I4TC1O4a0Fg.ttf",
                boldUrl = "https://fonts.gstatic.com/s/outfit/v15/QGYyz_MVcBeNP4NjuGObqx1XmO1I4deyO4a0Fg.ttf",
            ),
            QuickFont(
                "space_grotesk", Res.string.app_font_extra_space_grotesk,
                regularUrl = "https://fonts.gstatic.com/s/spacegrotesk/v22/V8mQoQDjQSkFtoMM3T6r8E7mF71Q-gOoraIAEj7oUXskPMU.ttf",
                boldUrl = "https://fonts.gstatic.com/s/spacegrotesk/v22/V8mQoQDjQSkFtoMM3T6r8E7mF71Q-gOoraIAEj4PVnskPMU.ttf",
            ),
            QuickFont(
                "fira_sans", Res.string.app_font_extra_fira_sans,
                regularUrl = "https://fonts.gstatic.com/s/firasans/v18/va9E4kDNxMZdWfMOD5Vvl4jO.ttf",
                boldUrl = "https://fonts.gstatic.com/s/firasans/v18/va9B4kDNxMZdWfMOD5VnLK3eRhf_.ttf",
            ),
            QuickFont(
                "source_sans_3", Res.string.app_font_extra_source_sans_3,
                regularUrl = "https://fonts.gstatic.com/s/sourcesans3/v20/nwpBtKy2OAdR1K-IwhWudF-R9QMylBJAV3Bo8Ky462EK9C4.ttf",
                boldUrl = "https://fonts.gstatic.com/s/sourcesans3/v20/nwpBtKy2OAdR1K-IwhWudF-R9QMylBJAV3Bo8Kxf7GEK9C4.ttf",
            ),
            QuickFont(
                "bitter", Res.string.app_font_extra_bitter,
                regularUrl = "https://fonts.gstatic.com/s/bitter/v42/raxhHiqOu8IVPmnRc6SY1KXhnF_Y8fbfOLjOWA.ttf",
                boldUrl = "https://fonts.gstatic.com/s/bitter/v42/raxhHiqOu8IVPmnRc6SY1KXhnF_Y8RHYOLjOWA.ttf",
            ),
            QuickFont(
                "quicksand", Res.string.app_font_extra_quicksand,
                regularUrl = "https://fonts.gstatic.com/s/quicksand/v37/6xK-dSZaM9iE8KbpRA_LJ3z8mH9BOJvgkP8o58a-xw.ttf",
                boldUrl = "https://fonts.gstatic.com/s/quicksand/v37/6xK-dSZaM9iE8KbpRA_LJ3z8mH9BOJvgkBgv58a-xw.ttf",
            ),
            QuickFont(
                "josefin_sans", Res.string.app_font_extra_josefin_sans,
                regularUrl = "https://fonts.gstatic.com/s/josefinsans/v34/Qw3PZQNVED7rKGKxtqIqX5E-AVSJrOCfjY46_DjQbMZhKg.ttf",
                boldUrl = "https://fonts.gstatic.com/s/josefinsans/v34/Qw3PZQNVED7rKGKxtqIqX5E-AVSJrOCfjY46_N_XbMZhKg.ttf",
            ),
            QuickFont(
                "libre_baskerville", Res.string.app_font_extra_libre_baskerville,
                regularUrl = "https://fonts.gstatic.com/s/librebaskerville/v24/kmKUZrc3Hgbbcjq75U4uslyuy4kn0olVQ-LglH6T17uj8Q4iDgNK.ttf",
                boldUrl = "https://fonts.gstatic.com/s/librebaskerville/v24/kmKUZrc3Hgbbcjq75U4uslyuy4kn0olVQ-LglH6T17ujFgkiDgNK.ttf",
            ),
            QuickFont(
                "bebas_neue", Res.string.app_font_extra_bebas_neue,
                regularUrl = "https://fonts.gstatic.com/s/bebasneue/v16/JTUSjIg69CK48gW7PXoo9Wlhzg.ttf",
                boldUrl = "https://fonts.gstatic.com/s/bebasneue/v16/JTUSjIg69CK48gW7PXoo9Wlhzg.ttf",
            ),
            QuickFont(
                "lora", Res.string.app_font_extra_lora,
                regularUrl = "https://fonts.gstatic.com/s/lora/v37/0QI6MX1D_JOuGQbT0gvTJPa787weuxJBkqg.ttf",
                boldUrl = "https://fonts.gstatic.com/s/lora/v37/0QI6MX1D_JOuGQbT0gvTJPa787z5vBJBkqg.ttf",
            ),
            QuickFont(
                "karla", Res.string.app_font_extra_karla,
                regularUrl = "https://fonts.gstatic.com/s/karla/v33/qkBIXvYC6trAT55ZBi1ueQVIjQTD-JqaE0lP.ttf",
                boldUrl = "https://fonts.gstatic.com/s/karla/v33/qkBIXvYC6trAT55ZBi1ueQVIjQTDH52aE0lP.ttf",
            ),
            QuickFont(
                "barlow", Res.string.app_font_extra_barlow,
                regularUrl = "https://fonts.gstatic.com/s/barlow/v13/7cHpv4kjgoGqM7E_DMs8.ttf",
                boldUrl = "https://fonts.gstatic.com/s/barlow/v13/7cHqv4kjgoGqM7E3t-4s51op.ttf",
            ),
            QuickFont(
                "mulish", Res.string.app_font_extra_mulish,
                regularUrl = "https://fonts.gstatic.com/s/mulish/v18/1Ptyg83HX_SGhgqO0yLcmjzUAuWexZNR8aevHg.ttf",
                boldUrl = "https://fonts.gstatic.com/s/mulish/v18/1Ptyg83HX_SGhgqO0yLcmjzUAuWexXRW8aevHg.ttf",
            ),
            QuickFont(
                "libre_franklin", Res.string.app_font_extra_libre_franklin,
                regularUrl = "https://fonts.gstatic.com/s/librefranklin/v20/jizOREVItHgc8qDIbSTKq4XkRg8T88bjFuXOnduhLsWkANDM.ttf",
                boldUrl = "https://fonts.gstatic.com/s/librefranklin/v20/jizOREVItHgc8qDIbSTKq4XkRg8T88bjFuXOnduhycKkANDM.ttf",
            ),
        )

    private val fontsById = fonts.associateBy(QuickFont::id)

    private val httpClient =
        sharedOkHttpClient
            .newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()

    fun find(id: String): QuickFont? = fontsById[id]

    fun isSupportedId(id: String): Boolean = id in fontsById

    fun isDownloaded(
        context: Context,
        id: String,
    ): Boolean {
        val font = find(id) ?: return false
        val directory = fontDirectory(context, font)
        val regular = File(directory, font.regularFileName)
        val bold = File(directory, font.boldFileName)
        if (!regular.isFile || !bold.isFile) return false
        return runCatching {
            Typeface.createFromFile(regular)
            Typeface.createFromFile(bold)
            true
        }.getOrDefault(false)
    }

    fun loadFontFamily(
        context: Context,
        id: String,
    ): FontFamily {
        val font = find(id) ?: return FontFamily.Default
        if (!isDownloaded(context, id)) return FontFamily.Default
        val directory = fontDirectory(context, font)
        val regular = File(directory, font.regularFileName)
        val bold = File(directory, font.boldFileName)

        return runCatching {
            FontFamily(
                Font(regular, FontWeight.Normal, FontStyle.Normal),
                Font(bold, FontWeight.Bold, FontStyle.Normal),
            )
        }.getOrDefault(FontFamily.Default)
    }

    suspend fun downloadedFontIds(context: Context): Set<String> =
        withContext(Dispatchers.IO) {
            fonts.mapNotNullTo(mutableSetOf()) { font ->
                recoverInterruptedInstall(context, font)
                font.id.takeIf { isDownloaded(context, it) }
            }
        }

    suspend fun downloadFonts(
        context: Context,
        id: String,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            val font = find(id) ?: return@withContext Result.failure(IllegalArgumentException("Unknown quick font"))
            recoverInterruptedInstall(context, font)
            val directory = fontDirectory(context, font)
            val staging =
                stagingDirectory(context, font).apply {
                    deleteRecursively()
                    mkdirs()
                }
            val backup = backupDirectory(context, font)
            val temporaryRegular = File(staging, font.regularFileName)
            val temporaryBold = File(staging, font.boldFileName)

            runCatching {
                downloadToFile(font.regularUrl, temporaryRegular)
                downloadToFile(font.boldUrl, temporaryBold)
                Typeface.createFromFile(temporaryRegular)
                Typeface.createFromFile(temporaryBold)
                activate(directory, staging, backup)
            }.also {
                staging.deleteRecursively()
                if (directory.exists()) backup.deleteRecursively()
            }
        }

    private fun fontDirectory(
        context: Context,
        font: QuickFont,
    ): File = File(context.filesDir, "$FONT_DIRECTORY/${font.directoryName}")

    private fun stagingDirectory(
        context: Context,
        font: QuickFont,
    ): File = File(context.filesDir, "$FONT_DIRECTORY/.${font.directoryName}.installing")

    private fun backupDirectory(
        context: Context,
        font: QuickFont,
    ): File = File(context.filesDir, "$FONT_DIRECTORY/.${font.directoryName}.previous")

    private suspend fun downloadToFile(
        url: String,
        destination: File,
    ) {
        val trustedUrl =
            url.toHttpUrlOrNull()?.takeIf { it.isHttps && it.host == "fonts.gstatic.com" }
                ?: error("Google Fonts returned an untrusted font URL")
        val request =
            Request
                .Builder()
                .url(trustedUrl)
                .build()
        executeRequest(request) { response ->
            requireTrustedResponse(response, "fonts.gstatic.com")
            require(response.isSuccessful) { "Font download returned ${response.code}" }
            response.body.contentLength().takeIf { it > MAX_FONT_BYTES }?.let {
                error("Font is larger than 20 MB")
            }
            response.body.byteStream().use { input ->
                destination.outputStream().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var copied = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= MAX_FONT_BYTES) { "Font is larger than 20 MB" }
                        output.write(buffer, 0, count)
                    }
                }
            }
        }
    }

    private suspend fun <T> executeRequest(
        request: Request,
        transform: (Response) -> T,
    ): T =
        suspendCancellableCoroutine { continuation ->
            val call = httpClient.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(
                        call: Call,
                        e: IOException,
                    ) {
                        if (continuation.isActive) continuation.resumeWith(Result.failure(e))
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response,
                    ) {
                        val result = runCatching { response.use(transform) }
                        if (continuation.isActive) continuation.resumeWith(result)
                    }
                },
            )
        }

    private fun requireTrustedResponse(
        response: Response,
        expectedHost: String,
    ) {
        val url = response.request.url
        require(url.isHttps && url.host == expectedHost) { "Google Fonts returned an untrusted response" }
        require(!response.isRedirect) { "Google Fonts returned an unexpected redirect" }
    }

    private fun replaceAtomically(
        source: File,
        destination: File,
    ) {
        Os.rename(source.absolutePath, destination.absolutePath)
    }

    private fun activate(
        directory: File,
        staging: File,
        backup: File,
    ) {
        backup.deleteRecursively()
        var movedPrevious = false
        try {
            if (directory.exists()) {
                replaceAtomically(directory, backup)
                movedPrevious = true
            }
            replaceAtomically(staging, directory)
            backup.deleteRecursively()
        } catch (failure: Throwable) {
            if (!directory.exists() && movedPrevious && backup.exists()) {
                replaceAtomically(backup, directory)
            }
            throw failure
        }
    }

    private fun recoverInterruptedInstall(
        context: Context,
        font: QuickFont,
    ) {
        val directory = fontDirectory(context, font)
        val backup = backupDirectory(context, font)
        if (!directory.exists() && backup.exists()) {
            val _ = runCatching { replaceAtomically(backup, directory) }
        }
        if (directory.exists()) backup.deleteRecursively()
    }
}
