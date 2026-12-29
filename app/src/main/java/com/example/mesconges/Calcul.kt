package com.example.mesconges

import java.time.DayOfWeek.SATURDAY
import java.time.DayOfWeek.SUNDAY
import java.time.LocalDate

enum class Compteur { CONGE, RECUP }

data class Conge(val debut: LocalDate, val fin: LocalDate, val compteur: Compteur = Compteur.CONGE,
    val debutApresMidi: Boolean = false, val finMidi: Boolean = false)

data class Etat(val conges: List<Conge> = emptyList(), val initiaux: Map<Int, Double> = emptyMap(),
    val recupAcquise: Double = 0.0, val ouvrables: Boolean = false, val pentecoteTravaillee: Boolean = false,
    val premiere: Int = 2026, val report: Double = 0.0, val gratuits: Set<LocalDate> = emptySet())

data class Soldes(val n1: Double, val n: Double) { val total get() = n1 + n }

/** Année de début de la période 1er juin - 31 mai. */
fun periode(d: LocalDate) = if (d.monthValue >= 6) d.year else d.year - 1

fun paques(y: Int): LocalDate {
    val a = y % 19; val b = y / 100; val c = y % 100
    val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
    val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
    val n = h + l - 7 * ((a + 11 * h + 22 * l) / 451) + 114
    return LocalDate.of(y, n / 31, n % 31 + 1)
}

fun feries(y: Int, pentecoteTravaillee: Boolean = false): Map<LocalDate, String> {
    fun j(m: Int, d: Int) = LocalDate.of(y, m, d)
    val p = paques(y)
    val tous = mapOf(j(1, 1) to "Jour de l’an", p.plusDays(1) to "Lundi de Pâques", j(5, 1) to "Fête du Travail",
        j(5, 8) to "Victoire 1945", p.plusDays(39) to "Ascension", p.plusDays(50) to "Pentecôte",
        j(7, 14) to "Fête nationale", j(8, 15) to "Assomption", j(11, 1) to "Toussaint",
        j(11, 11) to "Armistice", j(12, 25) to "Noël", j(12, 26) to "Saint-Etienne",
        p.minusDays(2) to "Vendredi Saint")
    return if (pentecoteTravaillee) tous - p.plusDays(50) else tous
}

private fun Etat.ferie(d: LocalDate) = d in feries(d.year, pentecoteTravaillee)
private fun Etat.ouvre(d: LocalDate) = d.dayOfWeek != SATURDAY && d.dayOfWeek != SUNDAY && !ferie(d)
private fun dates(a: LocalDate, b: LocalDate) = generateSequence(a) { it.plusDays(1) }.takeWhile { it <= b }

/** Jours décomptés par date. */
fun Etat.jours(c: Conge): Map<LocalDate, Double> {
    if (dates(c.debut, c.fin).none { ouvre(it) }) return emptyMap()
    val samedis = ouvrables && c.compteur == Compteur.CONGE
    var dernier = c.fin
    // En ouvrables, on compte jusqu'à la veille de la reprise.
    if (samedis && !c.finMidi) while (!ouvre(dernier.plusDays(1))) dernier = dernier.plusDays(1)
    val res = dates(c.debut, dernier)
        .filter { if (samedis) it.dayOfWeek != SUNDAY && !ferie(it) else ouvre(it) }
        .associateWith { 1.0 }.toMutableMap()
    if (c.debutApresMidi) res[c.debut]?.let { res[c.debut] = it - 0.5 }
    if (c.finMidi) res[c.fin]?.let { res[c.fin] = it - 0.5 }
    return res
}

fun Etat.initial(p: Int) = initiaux[p] ?: if (ouvrables) 30.0 else 25.0

fun Etat.veilleSamediFerie(d: LocalDate) = d.plusDays(1).let { it.dayOfWeek == SATURDAY && ferie(it) }
fun Etat.gratuit(d: LocalDate) = d in gratuits && veilleSamediFerie(d)

/** Jours réellement retirés du compteur. */
fun Etat.decomptes(c: Conge) = jours(c).filterKeys { !gratuit(it) }
private fun Etat.decompte(k: Compteur, garder: (LocalDate) -> Boolean) =
    conges.filter { it.compteur == k }.sumOf { decomptes(it).filterKeys(garder).values.sum() }

/** N-1 est utilisé en premier ; au 1er juin, N devient N-1 et l’ancien N-1 est perdu. */
fun Etat.soldes(p: Int): Soldes {
    var n1 = report
    var a = premiere
    while (true) {
        val pris = decompte(Compteur.CONGE) { periode(it) == a }
        val surN1 = minOf(pris, maxOf(n1, 0.0))
        val s = Soldes(n1 - surN1, initial(a) - (pris - surN1))
        if (a >= p) return s
        n1 = s.n + minOf(s.n1, 0.0)
        a++
    }
}

fun Etat.soldeRecup() = recupAcquise - decompte(Compteur.RECUP) { true }
/** Jours de N déjà pris : N-1 absorbe les premiers jours de la période. */
fun Etat.prisN(p: Int, auj: LocalDate): Double {
    val s = soldes(p)
    val total = decompte(Compteur.CONGE) { periode(it) == p }
    val n1Depart = s.n1 + total - (initial(p) - s.n)
    val passes = decompte(Compteur.CONGE) { periode(it) == p && it < auj }
    return maxOf(passes - maxOf(n1Depart, 0.0), 0.0)
}
fun Etat.aVenirN(p: Int, auj: LocalDate) = initial(p) - soldes(p).n - prisN(p, auj)

private fun Conge.debutDemi() = debut.toEpochDay() * 2 + if (debutApresMidi) 1 else 0
private fun Conge.finDemi() = fin.toEpochDay() * 2 + if (finMidi) 0 else 1
fun Etat.libre(c: Conge) = conges.none { c.debutDemi() <= it.finDemi() && it.debutDemi() <= c.finDemi() }

fun encoder(e: Etat): String = buildList {
    add("R;${e.recupAcquise};${e.ouvrables};${e.pentecoteTravaillee}")
    add("N;${e.premiere};${e.report}")
    e.gratuits.forEach { add("G;$it") }
    e.initiaux.forEach { (p, v) -> add("I;$p;$v") }
    e.conges.forEach { add("C;${it.debut};${it.fin};${it.compteur};${it.debutApresMidi};${it.finMidi}") }
}.joinToString("\n")

fun decoder(s: String): Etat = s.lines().fold(Etat(premiere = 0)) { e, ligne ->
    val v = ligne.split(";")
    when (v[0]) {
        "R" -> e.copy(recupAcquise = v[1].toDouble(), ouvrables = v[2].toBoolean(), pentecoteTravaillee = v[3].toBoolean())
        "N" -> e.copy(premiere = v[1].toInt(), report = v[2].toDouble())
        "G" -> e.copy(gratuits = e.gratuits + LocalDate.parse(v[1]))
        "I" -> e.copy(initiaux = e.initiaux + (v[1].toInt() to v[2].toDouble()))
        "C" -> e.copy(conges = e.conges + Conge(LocalDate.parse(v[1]), LocalDate.parse(v[2]),
            Compteur.valueOf(v[3]), v[4].toBoolean(), v[5].toBoolean()))
        else -> e
    }
}
