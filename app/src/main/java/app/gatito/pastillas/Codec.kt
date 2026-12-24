package app.gatito.pastillas

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Convierte el plan a JSON y de vuelta. También lee los datos de la versión 1 (sin campo `v`). */
object Codec {
    fun encode(p: Plan): String = JSONObject()
        .put("v", 2).put("start", p.start.toString()).put("goalDays", p.goalDays).put("bonusCafes", p.bonusCafes)
        .put("celebrated", JSONArray(p.celebrated.toList()))
        .put("snoozes", JSONObject().also { o -> p.snoozes.forEach { (k, v) -> o.put(k, v.toString()) } })
        .put("redemptions", JSONArray(p.redemptions.map { it.at.toString() }))
        .put("meds", JSONArray(p.meds.map { m ->
            JSONObject().put("id", m.id).put("name", m.name).put("dose", m.dose).put("times", JSONArray(m.times.map { it.toString() }))
                .put("from", m.from.toString()).put("repeat", m.repeat.name).put("weekdays", JSONArray(m.weekdays.toList())).put("everyN", m.everyN)
                .put("color", m.color).put("icon", m.icon).put("archived", m.archived).put("perDose", m.perDose).put("lowAt", m.lowAt)
                .put("remind", m.remind).put("lead", m.lead).put("followUp", m.followUp).also { o -> m.stock?.let { o.put("stock", it) } }
        }))
        .put("days", JSONObject().also { o ->
            p.days.forEach { (d, l) ->
                o.put(d.toString(), JSONArray(l.map { x ->
                    JSONObject().put("m", x.medId).put("n", x.name).put("t", x.time.toString()).put("s", x.status.ordinal).also { j ->
                        if (x.amount.isNotEmpty()) j.put("d", x.amount)
                        x.at?.let { j.put("at", it.toString()) }
                        if (x.used > 0) j.put("u", x.used)
                    }
                }))
            }
        })
        .put("feels", JSONObject().also { o -> p.feels.forEach { (d, x) -> o.put(d.toString(), JSONObject().put("l", x.level).put("n", x.note)) } })
        .put("visits", JSONArray(p.visits.map { JSONObject().put("id", it.id).put("kind", it.kind.name).put("title", it.title).put("at", it.at.toString()).put("note", it.note).put("leads", JSONArray(it.leads.toList())).put("every", it.every) }))
        .put("redemptionPrizes", JSONArray(p.redemptions.map { it.prize }))
        .put("prefs", p.prefs.run {
            JSONObject().put("lang", lang?.name ?: "").put("pet", pet.name).put("name", name).put("mode", mode.name).put("palette", palette.name).put("animations", animations).put("privacy", privacy)
                .put("hideNames", hideNames).put("widgetCat", widgetCat).put("widgetCafes", widgetCafes).put("widgetOpacity", widgetOpacity)
                .put("catMessages", catMessages).put("hat", hat).put("prop", prop).put("contact", contact).put("phone", phone).put("prize", prize).put("pickPrize", pickPrize).put("fixed", fixed).put("prizeDays", prizeDays).put("prizeFrom", prizeFrom?.toString() ?: "")
                .put("prizes", JSONArray(prizes.map { JSONObject().put("name", it.name).put("icon", it.icon) })).put("mine", mine).put("phrases", JSONArray(phrases))
                .put("cats", JSONArray(cats.map { JSONObject().put("name", it.name).put("base", it.base.name).put("fur", it.fur.name).put("eyes", it.eyes.name) })).put("widgetTip", widgetTip).put("card", card.run {
                    JSONObject().put("pet", pet?.name ?: "").put("pose", pose.name).put("palette", palette?.name ?: "").put("light", light?.toString() ?: "").put("square", square)
                        .put("title", title).put("streak", streak).put("progress", progress).put("date", date).put("name", name).put("accessories", accessories) })
        }).toString()

    fun decode(json: String): Plan {
        val o = JSONObject(json)
        if (!o.has("v")) return decodeV1(o)
        require(o.getInt("v") == 2) { "Versión de datos desconocida" }
        val meds = o.getJSONArray("meds").objects().map { m ->
            Med(
                m.getString("id"), m.getString("name"), m.getJSONArray("times").strings().map(LocalTime::parse), LocalDate.parse(m.getString("from")),
                m.getString("dose"), Repeat.valueOf(m.getString("repeat")), m.getJSONArray("weekdays").ints().filter { it in 1..7 }.toSet(), m.getInt("everyN").coerceAtLeast(1),
                m.getInt("color").coerceIn(MED_COLORS.indices), m.getInt("icon").coerceIn(MED_ICONS.indices), m.getBoolean("archived"),
                if (m.has("stock")) m.getInt("stock").coerceAtLeast(0) else null, m.getInt("perDose").coerceAtLeast(1), m.getInt("lowAt"),
                m.getBoolean("remind"), m.getInt("lead"), m.getInt("followUp"),
            )
        }
        val days = o.getJSONObject("days").let { d ->
            d.keys().asSequence().associate { k ->
                LocalDate.parse(k) to d.getJSONArray(k).objects().map { x ->
                    Dose(x.getString("m"), x.getString("n"), x.optString("d"), LocalTime.parse(x.getString("t")), Status.entries[x.getInt("s")],
                        if (x.has("at")) LocalDateTime.parse(x.getString("at")) else null, x.optInt("u"))
                }
            }
        }
        val s = o.getJSONObject("snoozes")
        val q = o.getJSONObject("prefs")
        val prizes = o.optJSONArray("redemptionPrizes")?.strings()
        val cats = q.optJSONArray("cats")?.objects()?.map { x ->
            CatLook(x.getString("name").take(20), COATS.map { it.second }.firstOrNull { it.name == x.optString("base") } ?: Pet.TIGER,
                Fur.entries.firstOrNull { it.name == x.optString("fur") } ?: Fur.GRIS, Eyes.entries.firstOrNull { it.name == x.optString("eyes") } ?: Eyes.VERDE)
        }.orEmpty().take(MAX_CATS)
        return Plan(
            meds, days, o.getJSONArray("redemptions").strings().mapIndexed { i, t -> Redemption(i + 1, LocalDateTime.parse(t), prizes?.getOrNull(i) ?: q.getString("prize")) },
            o.getInt("bonusCafes").coerceAtLeast(0), o.getJSONArray("celebrated").ints().toSet(),
            s.keys().asSequence().associateWith { LocalDateTime.parse(s.getString(it)) }, LocalDate.parse(o.getString("start")), o.getInt("goalDays").coerceIn(1, 366),
            Prefs(
                Pet.entries.firstOrNull { it.name == q.optString("pet") && (it != Pet.MIO || cats.isNotEmpty()) } ?: Pet.PADME, q.getString("name"), Mode.valueOf(q.getString("mode")), Lang.entries.firstOrNull { it.name == q.optString("lang") }, Palette.valueOf(q.getString("palette")), q.getBoolean("animations"), q.getBoolean("privacy"),
                q.getBoolean("hideNames"), q.getBoolean("widgetCat"), q.getBoolean("widgetCafes"), q.getInt("widgetOpacity").coerceIn(0, 100), q.getBoolean("catMessages"),
                q.getString("hat"), q.getString("prop"), q.getString("contact"), q.getString("phone").filter { it.isDigit() }, q.getString("prize"),
                // Antes de la 2.4 se escribía un solo premio: si no era café, se respeta como elección.
                q.optBoolean("pickPrize", q.getString("prize") != COFFEE), q.optString("fixed", COFFEE).ifBlank { COFFEE },
                q.optJSONArray("prizes")?.objects()?.map { Prize(it.getString("name").take(40), it.optString("icon")) }.orEmpty(),
                q.optInt("prizeDays", DAYS_PER_CAFE).takeIf { it in PRIZE_DAYS } ?: DAYS_PER_CAFE, q.optString("prizeFrom").takeIf { it.isNotBlank() }?.let(LocalDate::parse),
                cats, q.optInt("mine").coerceIn(0, maxOf(0, cats.size - 1)), q.optJSONArray("phrases")?.strings().orEmpty().take(MAX_PHRASES), q.optBoolean("widgetTip", true),
                q.optJSONObject("card")?.let(::card) ?: CardStyle(),
            ),
            o.optJSONObject("feels")?.let { f -> f.keys().asSequence().associate { k -> LocalDate.parse(k) to f.getJSONObject(k).let { Feel(it.getInt("l").coerceIn(1, 5), it.optString("n").take(MAX_NOTE)) } } }.orEmpty(),
            o.optJSONArray("visits")?.objects()?.map { x ->
                Visit(x.getString("id"), VisitKind.valueOf(x.getString("kind")), x.getString("title"), LocalDateTime.parse(x.getString("at")), x.optString("note"),
                    x.getJSONArray("leads").ints().filter { it in LEADS }.toSet(), x.optInt("every").coerceIn(0, 366))
            }.orEmpty().sortedBy { it.at },
        )
    }

    private fun card(o: JSONObject) = CardStyle(
        Pet.entries.firstOrNull { it.name == o.optString("pet") }, Mood.entries.firstOrNull { it.name == o.optString("pose") } ?: Mood.HAPPY,
        Palette.entries.firstOrNull { it.name == o.optString("palette") }, o.optString("light").toBooleanStrictOrNull(), o.optBoolean("square"),
        o.optString("title").take(40), o.optBoolean("streak", true), o.optBoolean("progress", true), o.optBoolean("date", true), o.optBoolean("name"), o.optBoolean("accessories", true),
    )

    private fun decodeV1(o: JSONObject): Plan {
        val taken = o.getJSONObject("taken").let { t -> t.keys().asSequence().associate { LocalDate.parse(it) to t.getJSONArray(it).strings() } }
        val stamps = o.getJSONArray("stamps").strings().map(LocalDate::parse).toSet()
        val start = LocalDate.parse(o.getString("start"))
        val first = (taken.keys + stamps).minOrNull()
        val last = (taken.keys + stamps).maxOrNull()
        val meds = o.getJSONArray("meds").objects().mapIndexed { i, m ->
            Med(m.getString("id"), m.getString("name"), listOf(LocalTime.parse(m.getString("time"))), minOf(start, first ?: start), color = i % MED_COLORS.size)
        }
        val days = if (first == null || last == null) emptyMap() else generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.associateWith { d ->
            val ids = taken[d].orEmpty()
            val done = ids.map { id -> meds.firstOrNull { it.id == id }.let { m -> Dose(id, m?.name ?: if (MEDICAL) "Medicamento" else "Hábito", "", m?.times?.first() ?: LocalTime.of(9, 0), Status.TAKEN) } }
            // Un día sellado estaba completo con los medicamentos que había entonces.
            if (d in stamps && done.isNotEmpty()) done else done + meds.filter { it.id !in ids }.map { Dose(it.id, it.name, "", it.times.first()) }
        }
        val theme = o.optString("theme", "AZUL")
        val plan = Plan(
            meds, days, List(o.getInt("claimed")) { Redemption(it + 1, (last ?: start).atTime(12, 0), o.getString("prize")) }, start = start, goalDays = o.getInt("totalDays"),
            prefs = Prefs(name = o.getString("name"), phone = o.getString("phone"), prize = o.getString("prize"), pickPrize = o.getString("prize") != COFFEE,
                palette = Palette.entries.firstOrNull { it.name == theme } ?: Palette.AZUL, mode = if (theme == "ROSADO") Mode.LIGHT else Mode.DARK),
        )
        // Antes bastaban 7 días sueltos: los cafés ya ganados así se conservan.
        return plan.copy(bonusCafes = maxOf(0, stamps.size / DAYS_PER_CAFE - plan.cafesEarned(last ?: start)))
    }

    private fun JSONArray.strings() = List(length()) { getString(it) }
    private fun JSONArray.ints() = List(length()) { getInt(it) }
    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
}
