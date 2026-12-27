package com.example.mesconges

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalculTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun conge(a: String, b: String = a, k: Compteur = Compteur.CONGE) = Conge(d(a), d(b), k)
    private fun Etat.avec(c: Conge) = copy(conges = conges + c)
    private fun egal(attendu: Double, obtenu: Double) = assertEquals(attendu, obtenu, 0.0)

    @Test fun paquesEtFeries() {
        assertEquals(d("2026-04-05"), paques(2026))
        assertEquals(d("2027-03-28"), paques(2027))
        assertTrue(d("2027-05-17") in feries(2027))
        assertFalse(d("2027-05-17") in feries(2027, true))
    }
    private fun soldes(e: Etat, p: Int, n1: Double, n: Double) = assertEquals(Soldes(n1, n), e.soldes(p))
    private val semaine = conge("2027-02-15", "2027-02-19")

    @Test fun n1UtiliseEnPremier() = soldes(Etat(report = 17.0).avec(semaine), 2026, 12.0, 25.0)
    @Test fun debordementSurN() = soldes(Etat(report = 1.0).avec(semaine), 2026, 0.0, 21.0)
    @Test fun basculeAu1erJuin() {
        soldes(Etat(report = 3.0), 2027, 25.0, 25.0)
        soldes(Etat(report = 1.0).avec(semaine), 2027, 21.0, 25.0)
    }
    @Test fun aChevalSurDeuxPeriodes() {
        val e = Etat().avec(conge("2027-05-31", "2027-06-04"))
        soldes(e, 2026, 0.0, 24.0)
        soldes(e, 2027, 20.0, 25.0)
    }
    @Test fun quatorzeJuilletNonCompte() =
        egal(4.0, Etat().jours(conge("2027-07-12", "2027-07-16")).values.sum())
    @Test fun demiJournee() = soldes(Etat().avec(conge("2027-02-15").copy(finMidi = true)), 2026, 0.0, 24.5)
    @Test fun veilleDeSamediFerie() {
        assertTrue(Etat().veilleSamediFerie(d("2027-04-30")))
        assertTrue(Etat().veilleSamediFerie(d("2027-05-07")))
        assertFalse(Etat().veilleSamediFerie(d("2027-05-14")))
    }
    @Test fun jourGratuit() {
        val e = Etat().avec(conge("2027-05-07"))
        soldes(e, 2026, 0.0, 24.0)
        soldes(e.copy(gratuits = setOf(d("2027-05-07"))), 2026, 0.0, 25.0)
    }
    @Test fun prisEtAVenirSurN() {
        val e = Etat(report = 1.0).avec(conge("2026-08-03", "2026-08-07")).avec(conge("2027-02-15"))
        egal(4.0, e.prisN(2026, d("2026-12-27")))
        egal(1.0, e.aVenirN(2026, d("2026-12-27")))
    }
    @Test fun recuperationSeparee() {
        val e = Etat(recupAcquise = 2.0).avec(conge("2027-02-05", k = Compteur.RECUP))
        egal(1.0, e.soldeRecup())
        soldes(e, 2026, 0.0, 25.0)
    }
    @Test fun samedisEnOuvrables() = egal(2.0, Etat(ouvrables = true).jours(conge("2027-02-19")).values.sum())
    @Test fun chevauchement() {
        val matin = conge("2027-02-15").copy(finMidi = true)
        val e = Etat().avec(matin)
        assertFalse(e.libre(matin))
        assertTrue(e.libre(conge("2027-02-15").copy(debutApresMidi = true)))
    }
    @Test fun sauvegardeRelue() {
        val e = Etat(listOf(semaine), mapOf(2026 to 27.0), 2.5, true, true, 2026, 17.0, setOf(d("2027-05-07")))
        assertEquals(e, decoder(encoder(e)))
    }
    @Test fun anciennesDonneesConservees() {
        val e = decoder("R;2.5;false;false\nC;2027-02-15;2027-02-19;CONGE;false;false")
        assertEquals(listOf(semaine), e.conges)
        assertEquals(0, e.premiere)
    }
}
