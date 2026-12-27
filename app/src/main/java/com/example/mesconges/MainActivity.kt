package com.example.mesconges

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Nuit = Color(0xFF14213D)
private val Carte = Color(0xFF21325A)
private val Ambre = Color(0xFFFCA311)
private val Bleu = Color(0xFF9CC9FF)
private val Corail = Color(0xFFF28482)
private val Violet = Color(0xFFC792EA)
private val Vert = Color(0xFF5EE6A8)
private val Blanc = Color(0xFFF5F7FF)

private fun LocalDate.fr() = format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRANCE))
private fun Double.fr() = if (this % 1 == 0.0) toInt().toString() else toString().replace('.', ',')

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        val prefs = getSharedPreferences("conges", MODE_PRIVATE)
        val lu = decoder(prefs.getString("etat", "") ?: "")
        val depart = if (lu.premiere == 0) lu.copy(premiere = periode(LocalDate.now())) else lu
        prefs.edit().putString("etat", encoder(depart)).apply()
        setContent {
            var etat by remember { mutableStateOf(depart) }
            MaterialTheme(darkColorScheme(primary = Ambre, onPrimary = Nuit, background = Nuit,
                onBackground = Blanc, surface = Carte, onSurface = Blanc)) {
                Surface(Modifier.fillMaxSize(), color = Nuit) {
                    App(etat) { etat = it; prefs.edit().putString("etat", encoder(it)).apply() }
                }
            }
        }
    }
}

@Composable
private fun App(e: Etat, maj: (Etat) -> Unit) {
    var onglet by remember { mutableIntStateOf(0) }
    val p = periode(LocalDate.now())
    BackHandler(onglet != 0) { onglet = 0 }
    Column(Modifier.safeDrawingPadding().padding(horizontal = 18.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (onglet) {
                0 -> Accueil(e, p, maj) { onglet = 1 }
                1 -> Calendrier(e, maj)
                else -> Reglages(e, p, maj)
            }
        }
        Row {
            listOf("Accueil", "Calendrier", "Réglages").forEachIndexed { i, t ->
                TextButton({ onglet = i }, Modifier.weight(1f)) { Text(t, color = if (i == onglet) Ambre else Blanc) }
            }
        }
    }
}

@Composable
private fun Bloc(modifier: Modifier = Modifier.fillMaxWidth(), contenu: @Composable ColumnScope.() -> Unit) =
    Column(modifier.background(Carte, RoundedCornerShape(12.dp)).padding(14.dp), content = contenu)

@Composable
private fun Nav(titre: String, avant: () -> Unit, apres: () -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(avant) { Text("‹", fontSize = 28.sp) }
        Text(titre, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        TextButton(apres) { Text("›", fontSize = 28.sp) }
    }

@Composable
private fun Pas(titre: String, valeur: Double, change: (Double) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(titre, Modifier.weight(1f))
        OutlinedButton({ change(-0.5) }) { Text("−") }
        Text(valeur.fr(), Modifier.padding(horizontal = 10.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        OutlinedButton({ change(0.5) }) { Text("+") }
    }

@Composable
private fun Choix(titre: String, coche: Boolean, change: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(titre, Modifier.weight(1f))
        Switch(coche, change)
    }

private fun LocalDate.jour() = format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE))

@Composable
private fun Accueil(e: Etat, p: Int, maj: (Etat) -> Unit, poser: () -> Unit) {
    val auj = LocalDate.now()
    val s = e.soldes(p)
    Text("Mes congés", fontSize = 24.sp, fontWeight = FontWeight.Bold)
    Text(auj.fr())
    if (auj.monthValue == 6 && p > e.premiere) {
        val perdus = maxOf(e.soldes(p - 1).n1, 0.0)
        Bloc { Text("Nouvelle période : N est devenu N-1 et un nouveau compteur N est créé. ${perdus.fr()} j de l’ancien N-1 sont perdus.") }
    }
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        Canvas(Modifier.size(200.dp).padding(8.dp)) {
            val trait = Stroke(13.dp.toPx())
            fun anneau(marge: Float, couleur: Color, reste: Double, total: Double) {
                val coin = Offset(marge, marge)
                val taille = Size(size.width - 2 * marge, size.height - 2 * marge)
                drawArc(Carte, 0f, 360f, false, coin, taille, style = trait)
                val angle = (360 * reste / maxOf(total, 0.5)).toFloat().coerceIn(0f, 360f)
                drawArc(couleur, -90f, angle, false, coin, taille, style = trait)
            }
            anneau(0f, Ambre, s.n, e.initial(p))
            anneau(18.dp.toPx(), Blanc, s.n1, e.initial(p - 1))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(s.total.fr(), fontSize = 52.sp, fontWeight = FontWeight.Bold)
            Text("jours en tout")
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Bloc(Modifier.weight(1f).border(2.dp, Blanc, RoundedCornerShape(12.dp))) {
            Text("N-1 (${p - 1}-$p)")
            Text("${s.n1.fr()} j", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("à poser avant le 31 mai ${p + 1}", color = Corail, fontSize = 13.sp)
        }
        Bloc(Modifier.weight(1f).border(2.dp, Ambre, RoundedCornerShape(12.dp))) {
            Text("N ($p-${p + 1})")
            Text("${s.n.fr()} j", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("sur ${e.initial(p).fr()} j", fontSize = 13.sp)
        }
    }
    Text("Année N ($p-${p + 1})", fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("initial" to e.initial(p), "pris" to e.prisN(p, auj), "à venir" to e.aVenirN(p, auj)).forEach { (t, v) ->
            Bloc(Modifier.weight(1f)) { Text(v.fr(), fontSize = 26.sp, fontWeight = FontWeight.Bold); Text(t) }
        }
    }
    Text("Les jours N-1 sont utilisés en premier.", fontSize = 13.sp)
    Bloc {
        Text("Récupération disponible : ${e.soldeRecup().fr()} j")
        Pas("Jours acquis", e.recupAcquise) { maj(e.copy(recupAcquise = maxOf(0.0, e.recupAcquise + it))) }
    }
    if (s.n1 < 0 || s.n < 0 || e.soldeRecup() < 0) Text("Attention : solde négatif", color = Corail)
    val prochain = (feries(auj.year, e.pentecoteTravaillee) + feries(auj.year + 1, e.pentecoteTravaillee))
        .filterKeys { it >= auj }.minByOrNull { it.key }
    prochain?.let { (d, nom) ->
        Bloc(Modifier.fillMaxWidth().border(2.dp, Corail, RoundedCornerShape(12.dp))) {
            Text("Prochain férié : $nom")
            Text(d.jour(), fontWeight = FontWeight.Bold)
        }
    }
    e.conges.filter { it.fin >= auj }.sortedBy { it.debut }.take(5).forEach { c ->
        Bloc {
            Text("${c.debut.fr()} au ${c.fin.fr()}", fontWeight = FontWeight.Bold)
            Text("${if (c.compteur == Compteur.CONGE) "Congés" else "Récupération"}, ${e.decomptes(c).values.sum().fr()} j")
        }
    }
    Button(poser, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(12.dp)) { Text("Poser un congé") }
}

@Composable
private fun Calendrier(e: Etat, maj: (Etat) -> Unit) {
    var mois by remember { mutableStateOf(YearMonth.now()) }
    var debut by remember { mutableStateOf<LocalDate?>(null) }
    var fin by remember { mutableStateOf<LocalDate?>(null) }
    var demande by remember { mutableStateOf<LocalDate?>(null) }
    var recup by remember { mutableStateOf(false) }
    var apresMidi by remember { mutableStateOf(false) }
    var midi by remember { mutableStateOf(false) }
    fun effacer() { debut = null; fin = null; apresMidi = false; midi = false; recup = false }

    Nav(mois.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.FRANCE)),
        { mois = mois.minusMonths(1) }, { mois = mois.plusMonths(1) })
    val p = periode(mois.atDay(1))
    if (p >= e.premiere) {
        val s = e.soldes(p)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Bloc(Modifier.weight(1f)) { Text("N-1 : ${s.n1.fr()} j") }
            Bloc(Modifier.weight(1f)) { Text("N : ${s.n.fr()} j") }
        }
    }
    Row { "LMMJVSD".forEach { Text("$it", Modifier.weight(1f), textAlign = TextAlign.Center) } }
    val jf = feries(mois.year, e.pentecoteTravaillee)
    val conges = e.conges.filter { it.compteur == Compteur.CONGE }.flatMap { e.jours(it).keys }.toSet()
    val recups = e.conges.filter { it.compteur == Compteur.RECUP }.flatMap { e.jours(it).keys }.toSet()
    val cases = List<LocalDate?>(mois.atDay(1).dayOfWeek.value - 1) { null } +
        (1..mois.lengthOfMonth()).map { mois.atDay(it) }
    cases.chunked(7).forEach { semaine ->
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 0..6) {
                val d = semaine.getOrNull(i)
                if (d == null) Spacer(Modifier.weight(1f))
                else {
                    val a = debut
                    val choisi = a != null && d >= a && d <= (fin ?: a)
                    val gratuit = e.gratuit(d)
                    val aConfirmer = !gratuit && e.veilleSamediFerie(d)
                    val fond = when {
                        choisi -> Blanc
                        gratuit -> Vert
                        aConfirmer -> Violet
                        d in jf -> Corail
                        d in conges -> Ambre
                        d in recups -> Bleu
                        i > 4 -> Carte
                        else -> Color.Transparent
                    }
                    val forme = RoundedCornerShape(8.dp)
                    val dernier = d.monthValue == 5 && d.dayOfMonth == 31
                    Box(Modifier.weight(1f).height(44.dp).background(fond, forme)
                        .border(2.dp, if (dernier) Blanc else Color.Transparent, forme)
                        .clickable {
                            val debutActuel = debut
                            if (gratuit || aConfirmer) demande = d
                            else if (debutActuel == null || fin != null || d < debutActuel) { effacer(); debut = d }
                            else fin = d
                        }, Alignment.Center) {
                        val marque = if (gratuit) " ✓" else if (aConfirmer) " ?" else ""
                        Text("${d.dayOfMonth}$marque",
                            color = if (fond == Carte || fond == Color.Transparent) Blanc else Nuit)
                    }
                }
            }
        }
    }
    listOf(Ambre to "Congé posé", Corail to "Jour férié", Violet to "À confirmer", Vert to "Gratuit", Bleu to "Récupération")
        .chunked(2).forEach { ligne ->
            Row { ligne.forEach { (couleur, texte) ->
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(14.dp).background(couleur, RoundedCornerShape(4.dp)))
                    Text(" $texte", fontSize = 14.sp)
                }
            } }
        }
    jf.filterKeys { YearMonth.from(it) == mois }.toSortedMap().forEach { (d, nom) -> Text("${d.jour()} : $nom", color = Corail) }
    if (mois.monthValue == 5) Text("31 mai : dernier jour de la période.", fontSize = 13.sp)

    demande?.let { d ->
        val gratuit = e.gratuit(d)
        val pose = e.conges.any { d in e.jours(it) }
        // Non / Fermer : le jour reste utilisable pour poser ou supprimer un congé.
        fun fermer() {
            val s = debut
            if (s != null && fin == null && d > s) fin = d
            else { effacer(); debut = d; if (pose) fin = d }
            demande = null
        }
        AlertDialog(
            onDismissRequest = { demande = null },
            title = { Text(if (gratuit) "Jour gratuit" else "Jour récupéré auprès de la direction ?") },
            text = { Text("${d.jour()}, veille du ${d.plusDays(1).jour()} férié." +
                if (!gratuit && pose) " Non : le jour reste décompté." else "") },
            confirmButton = {
                Button({ maj(e.copy(gratuits = if (gratuit) e.gratuits - d else e.gratuits + d)); demande = null }) {
                    Text(if (gratuit) "Remettre à confirmer" else "Oui")
                }
            },
            dismissButton = { OutlinedButton({ fermer() }) { Text(if (gratuit) "Fermer" else "Non") } })
    }

    val d = debut
    if (d == null) Text("Touchez le premier jour, puis le dernier.")
    else Bloc {
        val c = Conge(d, fin ?: d, if (recup) Compteur.RECUP else Compteur.CONGE, apresMidi, midi)
        val n = e.decomptes(c).values.sum()
        Text("${c.debut.fr()} au ${c.fin.fr()}", fontWeight = FontWeight.Bold)
        Choix("Sur la récupération", recup) { recup = it }
        Choix("Départ l’après-midi", apresMidi) { apresMidi = it }
        Choix("Fin à midi", midi) { midi = it }
        Text("${n.fr()} jour(s)")
        Button({ maj(e.copy(conges = e.conges + c)); effacer() }, Modifier.fillMaxWidth(),
            enabled = n > 0 && e.libre(c)) { Text("Valider") }
        e.conges.filter { c.debut <= it.fin && it.debut <= c.fin }.forEach { x ->
            OutlinedButton({ maj(e.copy(conges = e.conges - x)); effacer() }, Modifier.fillMaxWidth()) {
                Text("Supprimer : ${x.debut.fr()} au ${x.fin.fr()}")
            }
        }
    }
}

@Composable
private fun Reglages(e: Etat, p: Int, maj: (Etat) -> Unit) {
    var report by remember { mutableStateOf(e.report.fr()) }
    Text("Réglages", fontSize = 24.sp, fontWeight = FontWeight.Bold)
    Bloc {
        OutlinedTextField(report, {
            report = it
            it.replace(',', '.').toDoubleOrNull()?.let { v -> maj(e.copy(report = v)) }
        }, Modifier.fillMaxWidth(), label = { Text("Solde N-1 au 1er juin ${e.premiere}") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        Pas("Droit N $p-${p + 1}", e.initial(p)) {
            maj(e.copy(initiaux = e.initiaux + (p to maxOf(0.0, e.initial(p) + it))))
        }
        Choix("Compter en jours ouvrables", e.ouvrables) { maj(e.copy(ouvrables = it)) }
        Choix("Lundi de Pentecôte travaillé", e.pentecoteTravaillee) { maj(e.copy(pentecoteTravaillee = it)) }
    }
}
