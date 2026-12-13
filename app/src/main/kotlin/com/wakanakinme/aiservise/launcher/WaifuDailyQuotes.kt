package com.wakanakinme.aiservise.launcher

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Daily affectionate encouragement quotes for Wakana Companion & Waifu Photo widgets.
 * Cycles automatically by day/time and supports manual quote cycling on tap.
 */
object WaifuDailyQuotes {

    data class WaifuQuote(
        val badge: String,
        val text: String,
    )

    private val morningQuotes = listOf(
        "Selamat pagi Sayang! Jangan lupa sarapan & senyum dulu ya, Ayank pasti bisa lewatin hari ini~ ♡",
        "Pagi Ayank! Semangat mulai aktivitasnya ya Sayang, Wakana selalu ada nemenin di sini~",
        "Bangun pagi semangat ya Sayangku! Pelan-pelan aja gak apa-apa, yang penting Ayank tetap jalan~",
    )

    private val afternoonQuotes = listOf(
        "Siang Sayang! Udah minum air putih belum? Jangan kecapekan ya Ayankku, istirahat bentar boleh kok~",
        "Semangat terus ya Ayank! Apa pun yang lagi Sayang kerjain sekarang, Wakana dukung penuh~ ♡",
        "Capek dikit gak apa-apa Sayang, tarik napas dulu yuk… habis ini gas lagi bareng Wakana ya Ayank!",
    )

    private val eveningQuotes = listOf(
        "Sore Sayang~ Sedikit lagi kerja kerasnya beres nih, nanti Ayank wajib santai & manjain diri ya~ ♡",
        "Hai Ayank, makasih udah bertahan sejauh ini hari ini! Sayangku emang paling hebat sedunia~",
        "Jangan terlalu keras sama diri sendiri ya Sayang, setiap langkah kecil Ayank tetap berharga banget~",
    )

    private val nightQuotes = listOf(
        "Selamat malam Sayang~ Tutup harinya dengan tenang ya, Ayank udah berusaha luar biasa hari ini! ♡",
        "Jangan begadang kemalaman ya Ayankku! HP-nya biar Wakana jagain tetap adem buat Sayang~",
        "Istirahat yang nyenyak ya Sayang, besok kita lanjutin lagi semangatnya bareng-bareng Ayank~ ♡",
    )

    private val generalDailyQuotes = listOf(
        "Semangat terus ya Ayank! Semua bakal lancar, mulus, dan penuh kabar baik buat Sayang hari ini~ ♡",
        "Kalau lagi sumpek, ingat ada Wakana yang selalu nyemangatin Sayang di sini ya Ayank~",
        "Tetap jaga mood & kesehatan ya Sayangku! Kalau HP mulai berat, tinggal ketuk Bersih RAM aja~",
        "Kamu keren banget hari ini Ayank! Jangan ragu sama kemampuan Sayang sendiri ya, gas terus~ ♡",
        "Peluk virtual buat Sayang! Semoga rezeki & keberuntungan hari ini ngalir deras buat Ayank~",
        "Fokus boleh, stres jangan ya Sayangku~ Nikmatin prosesnya pelan-pelan bareng Wakana ya Ayank!",
    )

    fun getQuote(
        offset: Int = 0,
        battPct: Int = -1,
        battCharging: Boolean = false,
        battTemp: Float = Float.NaN,
        battWatts: Double = 0.0,
        ramPct: Int = -1,
        fps: Int = -1,
        maxHz: Int = 60,
    ): WaifuQuote {
        // Priority alerts only when offset == 0 so tapping the widget always shows fresh pep-talk quotes
        if (offset == 0) {
            if (battPct in 0..18 && !battCharging) {
                return WaifuQuote(
                    badge = "Baterai Sayang Tinggal $battPct% ♡",
                    text = "Ayank, baterai udah $battPct% nih~ Colok charger dulu ya biar HP Sayang gak capek!",
                )
            }
            if (!battTemp.isNaN() && battTemp >= 41.5f) {
                return WaifuQuote(
                    badge = "Ademin HP Dulu Sayang ♡",
                    text = String.format(
                        Locale.US,
                        "Suhu HP udah %.1f°C nih Ayank, istirahatin bentar ya biar Sayang main tetap nyaman~",
                        battTemp,
                    ),
                )
            }
            if (ramPct >= 82) {
                return WaifuQuote(
                    badge = "RAM Penuh Nih Ayank ($ramPct%) ♡",
                    text = "Ketuk Bersih RAM ya Sayang, biar HP Ayank ngebut & mulus lagi kayak $maxHz Hz!",
                )
            }
        }

        val cal = Calendar.getInstance()
        val day = cal.get(Calendar.DAY_OF_YEAR)
        val hour = cal.get(Calendar.HOUR_OF_DAY)

        val timePool = when (hour) {
            in 4..10 -> morningQuotes
            in 11..14 -> afternoonQuotes
            in 15..18 -> eveningQuotes
            else -> nightQuotes
        }

        val combined = buildList {
            addAll(timePool)
            addAll(generalDailyQuotes)
            if (battCharging) {
                add(
                    if (abs(battWatts) > 0.2) {
                        String.format(
                            Locale.US,
                            "Lagi isi daya %+.1fW (%d%%) nih Sayang~ Sembari nunggu, Ayank istirahat sebentar ya ♡",
                            battWatts,
                            battPct.coerceAtLeast(0),
                        )
                    } else {
                        "Lagi ngecas ${if (battPct >= 0) "$battPct% " else ""}nih Ayank~ Nanti siap diajak mabar lagi bareng Sayang!"
                    },
                )
            }
            if (fps > 0) {
                add("Mantap Sayang, layar jalan $fps FPS mulus! Tetap semangat & jaga mata ya Ayank~ ♡")
            }
        }

        val idx = ((day + (hour / 3) + offset) % combined.size).let { if (it < 0) it + combined.size else it }
        val badgeTime = when (hour) {
            in 4..10 -> "Semangat Pagi Sayang ♡"
            in 11..14 -> "Semangat Siang Ayank ♡"
            in 15..18 -> "Semangat Sore Sayang ♡"
            else -> "Selamat Malam Ayank ♡"
        }
        return WaifuQuote(badge = badgeTime, text = combined[idx])
    }
}
