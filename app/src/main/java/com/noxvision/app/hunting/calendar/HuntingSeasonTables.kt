package com.noxvision.app.hunting.calendar

import com.noxvision.app.hunting.calendar.HuntingSeasonData.Bundesland

/** Where the seasons of one state come from. */
data class SeasonSource(
    val ordinance: String,
    /** Version of the ordinance the table was taken from, as shown to the user. */
    val asOf: String,
    val url: String,
    /**
     * True if the table was compared with the official text in force, false if only the gazette
     * of [asOf] was found, so that later changes cannot be ruled out.
     */
    val currentTextConfirmed: Boolean,
    val note: String? = null
)

/**
 * Hunting seasons per state, one row per class so that every line can be compared with the
 * ordinance. German on purpose: these are the legal terms.
 *
 * Row format: `Wildart|Klasse|Zeiträume|Hinweis|gültig bis (yyyymmdd)`; the last two are optional.
 *  - period `1.8-31.1` (day.month, both days included), several separated by commas
 *  - `ganz` = all year
 *  - `!` in front of a period = only allowed under the condition given in the note
 *  - `-` = no hunting season
 *
 * The end "28.2" is taken literally from the ordinances, so 29 February counts as closed.
 * When sources disagreed the shorter season is used. Review all states every spring, as the
 * hunting year starts on 1 April, and then move [HuntingSeasonData.REVIEWED_ON] and
 * [HuntingSeasonData.REVIEW_DUE].
 */
internal object HuntingSeasonTables {

    /** Group title of the species a state lists without any season. */
    const val CLOSED_GROUP = "Ohne Jagdzeit"

    val sources: Map<Bundesland, SeasonSource> = mapOf(
        Bundesland.BADEN_WUERTTEMBERG to SeasonSource(
            "§ 10 DVO JWMG", "22.01.2026",
            "https://www.landesrecht-bw.de/bsbw/document/jlr-WildTManagGDVBWV12P10", true,
            "Vom 16. Februar bis 15. April gilt eine allgemeine Schonzeit für alle Wildtiere (§ 41 Abs. 2 JWMG) mit wenigen Ausnahmen."
        ),
        Bundesland.BAYERN to SeasonSource(
            "§ 19 AVBayJG", "31.10.2026",
            "https://www.gesetze-bayern.de/Content/Document/BayAVJG-19", true
        ),
        Bundesland.BERLIN to SeasonSource(
            "Berliner Jagdzeitenverordnung, 3. Änderungsverordnung", "06.09.2025",
            "https://www.parlament-berlin.de/ados/19/IIIPlen/vorgang/verordnungen/vo19-280.pdf", true,
            "Gegen die Verordnung ist ein Normenkontrollverfahren anhängig."
        ),
        Bundesland.BRANDENBURG to SeasonSource(
            "§ 5 BbgJagdDV", "24.03.2026",
            "https://bravors.brandenburg.de/verordnungen/bbgjagddv", true
        ),
        Bundesland.BREMEN to SeasonSource(
            "Bremische Jagdzeitenverordnung", "03.06.2019",
            "https://www.transparenz.bremen.de/", false
        ),
        Bundesland.HAMBURG to SeasonSource(
            "§ 2 Verordnung über jagdrechtliche Regelungen", "01.04.2014",
            "https://www.landesrecht-hamburg.de/bsha/document/jlr-NNLHH00006964NN00000000003", true
        ),
        Bundesland.HESSEN to SeasonSource(
            "§ 2 HJagdV", "01.04.2026",
            "https://rp-kassel.hessen.de/sites/rp-kassel.hessen.de/files/2026-03/gvbl_2026_nr_14_aendvo_hjagdvo_regelungstext.pdf",
            true
        ),
        Bundesland.MECKLENBURG_VORPOMMERN to SeasonSource(
            "JagdZVO M-V", "04.03.2025",
            "https://www.landesrecht-mv.de/bsmv/document/jlr-NNLMV000071C1", true
        ),
        Bundesland.NIEDERSACHSEN to SeasonSource(
            "§ 3 DVO-NJagdG", "06.10.2026",
            "https://www.ml.niedersachsen.de/download/163729/Aktuelle_Jagdzeiten_in_Niedersachsen_Stand_06.10.2026_.pdf",
            true
        ),
        Bundesland.NORDRHEIN_WESTFALEN to SeasonSource(
            "LJZeitVO NRW", "29.03.2024",
            "https://recht.nrw.de/lrgv/rechtsverordnung/29032024-verordnung-ueber-die-jagdzeiten-landesjagdzeitenverordnung-ljzeitvo1/",
            true, "Neue Jagdzeiten sind geplant."
        ),
        Bundesland.RHEINLAND_PFALZ to SeasonSource(
            "§ 42 LJVO", "25.07.2013",
            "https://www.landesrecht.rlp.de/bsrp/document/jlr-JagdVRP2013pP42", true,
            "Die Verordnung ist bis 31.03.2027 befristet."
        ),
        Bundesland.SAARLAND to SeasonSource(
            "DV-SJG, Anlage 3", "28.01.2022",
            "https://recht.saarland.de/bssl/document/jlr-JagdGDVSL2000V25Anlage3", true
        ),
        Bundesland.SACHSEN to SeasonSource(
            "§ 4 SächsJagdVO", "01.10.2021",
            "https://www.revosax.sachsen.de/vorschrift/12563-Saechsische-Jagdverordnung", true
        ),
        Bundesland.SACHSEN_ANHALT to SeasonSource(
            "§ 19 LJagdG-DVO, 5. Änderungsverordnung", "01.12.2026",
            "https://www.landesrecht.sachsen-anhalt.de/bsst/document/jlr-NNLST00004418NN00000000106", true,
            "Die Änderung ist sehr neu. Ältere Übersichten nennen noch andere Zeiten, etwa für Rehwild."
        ),
        Bundesland.SCHLESWIG_HOLSTEIN to SeasonSource(
            "§ 2 JagdZV SH", "02.08.2024",
            "https://www.gesetze-rechtsprechung.sh.juris.de/bssh/document/jlr-JagdZVSH2019pP2", true
        ),
        Bundesland.THUERINGEN to SeasonSource(
            "ThürJZVO", "16.10.2019",
            "https://landesrecht.thueringen.de/perma?j=JagdzeitV_TH", true,
            "Zusätzlich gilt bis 31.03.2027 die befristete ThürVSRVO. Ihre Freigabe von Rehböcken und Schmalrehen ab " +
                "1. April gilt danach nur, wenn sie verlängert wird, und ist deshalb hier nicht enthalten."
        )
    )

    val tables: Map<Bundesland, String> = mapOf(
        Bundesland.BADEN_WUERTTEMBERG to """
            Rotwild|Schmaltiere und Schmalspießer|1.5-15.6, 1.8-31.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Damwild|Schmaltiere und Schmalspießer|1.5-31.5, 1.8-31.1
            Damwild|Hirsche, Alttiere, Kälber|1.9-31.1
            Sikawild|Hirsche, Schmaltiere, Schmalspießer|1.5-31.1
            Sikawild|Alttiere, Kälber|1.8-31.1
            Rehwild|Böcke, Schmalrehe|1.5-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Gamswild|Jährlinge|1.7-31.1
            Gamswild|übrige|1.9-31.1
            Muffelwild|Widder|1.5-31.5, 1.9-31.1
            Muffelwild|Schafe, Lämmer|1.9-31.1
            Schwarzwild|alle|16.4-15.2
            Schwarzwild|alle|!16.2-15.4|nur in der offenen Landschaft und bis 200 m in den Wald, im März bei Schnee im ganzen Wald; laut Landesjagdverband wegen der Schweinepest ausgesetzt, vorher Behörde fragen
            Hase und Kaninchen|Feldhase|1.10-31.12
            Hase und Kaninchen|Wildkaninchen|1.10-15.2
            Hase und Kaninchen|Jungkaninchen|16.4-15.2
            Raubwild|Fuchs|1.7-15.2
            Raubwild|Fuchs|!16.2-28.2|nur in Gebieten mit Hegegemeinschaft oder Konzept
            Raubwild|Jungfuchs|!16.4-30.6|nur in Gebieten mit Hegegemeinschaft oder Konzept
            Raubwild|Dachs|1.8-31.12
            Raubwild|Jungdachs|1.6-31.12
            Raubwild|Steinmarder, Baummarder, Iltis, Hermelin|1.10-15.2
            Raubwild|Waschbär, Marderhund, Mink, Nutria|16.4-15.2
            Wildtauben|Ringeltaube, Türkentaube|1.11-10.2
            Gänse und Schwäne|Graugans|1.8-31.1
            Gänse und Schwäne|Kanadagans|1.8-15.2
            Gänse und Schwäne|junge Graugans, junge Kanadagans|16.4-15.2
            Gänse und Schwäne|Nilgans, Rostgans|16.4-15.2
            Gänse und Schwäne|Höckerschwan|1.11-15.1
            Wildenten|Stockente, Schnatterente|1.9-15.1
            Wildenten|Pfeif-, Krick-, Reiher-, Tafelente|1.10-15.1
            Übriges Federwild|Fasan|1.10-31.12
            Übriges Federwild|Waldschnepfe|1.10-31.12
            Übriges Federwild|Blässhuhn|1.10-15.1
            Übriges Federwild|Rabenkrähe, Elster|1.8-15.2|nicht in Naturschutzgebieten und an Naturdenkmalen
            Ohne Jagdzeit|Rebhuhn, Auerhuhn, Haselhuhn, übrige Enten, übrige Gänse|-
        """,
        Bundesland.BAYERN to """
            Rotwild|Schmaltiere und Schmalspießer|1.5-15.1
            Rotwild|Alttiere, Kälber|16.7-15.1
            Rotwild|übrige Hirsche|1.8-15.1
            Damwild|Schmaltiere und Schmalspießer|1.7-31.1
            Damwild|Hirsche, Alttiere, Kälber|1.9-31.1
            Sikawild|Schmaltiere und Schmalspießer|1.7-31.1
            Sikawild|Hirsche, Alttiere, Kälber|1.9-31.1
            Rehwild|Böcke|16.4-15.10
            Rehwild|Schmalrehe|16.4-15.1
            Rehwild|Geißen, Kitze|1.9-15.1
            Gamswild|alle|1.8-15.12
            Muffelwild|alle|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|16.10-31.12
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs, Waschbär, Marderhund, Mink, Nutria|ganz
            Raubwild|Dachs|1.8-31.1
            Raubwild|Jungdachs|16.4-31.1
            Raubwild|Steinmarder|1.8-28.2
            Raubwild|junger Steinmarder|1.6-28.2
            Raubwild|Baummarder|16.10-28.2
            Raubwild|Iltis, Hermelin, Mauswiesel|1.8-28.2
            Wildtauben|Ringeltaube, Türkentaube|1.11-20.2
            Wildtauben|Ringeltaube in Trupps|!21.2-31.3, !20.8-31.10|nur zur Schadensabwehr, Trupps ab drei Tauben
            Wildtauben|junge Ringeltaube in Trupps|!21.2-31.10|nur zur Schadensabwehr, Trupps ab drei Tauben
            Gänse und Schwäne|Graugans, Kanadagans|1.8-28.2
            Gänse und Schwäne|sitzende Junggänse (Grau- und Kanadagans)|1.7-31.7
            Gänse und Schwäne|Nilgans|ganz
            Gänse und Schwäne|Rostgans|1.9-28.2
            Gänse und Schwäne|junge Rostgans|ganz
            Gänse und Schwäne|Bläss-, Saat-, Ringelgans|1.11-15.1
            Gänse und Schwäne|Höckerschwan|1.11-20.2
            Wildenten|Stockente|1.9-15.1
            Wildenten|Pfeif-, Krick-, Spieß-, Berg-, Reiher-, Tafel-, Samt-, Trauerente|1.10-15.1
            Übriges Federwild|Rebhuhn|1.9-31.10
            Übriges Federwild|Fasan|1.10-31.12
            Übriges Federwild|Wildtruthahn|15.3-15.5, 1.10-15.1
            Übriges Federwild|Wildtruthenne|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Blässhuhn|11.9-20.2
            Übriges Federwild|Lach-, Sturm-, Silber-, Mantel-, Heringsmöwe|1.10-10.2
            Übriges Federwild|Rabenkrähe, Nebelkrähe, Elster, Eichelhäher|16.7-14.3
            Übriges Federwild|Graureiher|!16.9-31.10|nur im Umkreis von 200 m um geschlossene Gewässer
            Ohne Jagdzeit|Fischotter, Goldschakal|-
        """,
        Bundesland.BERLIN to """
            Rotwild|Kälber|1.8-28.2
            Rotwild|Schmalspießer|1.6-28.2
            Rotwild|Schmaltiere|1.6-31.1
            Rotwild|Hirsche, Alttiere|1.8-31.1
            Damwild|Kälber|1.9-28.2
            Damwild|Schmalspießer|1.7-28.2
            Damwild|Schmaltiere|1.7-31.1
            Damwild|Hirsche, Alttiere|1.9-31.1
            Sikawild|Kälber|1.9-28.2
            Sikawild|Schmalspießer|1.7-28.2
            Sikawild|Schmaltiere|1.7-31.1
            Sikawild|Hirsche, Alttiere|1.9-31.1
            Rehwild|Böcke, Schmalrehe|1.4-31.5, 1.8-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Muffelwild|alle|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Wildkaninchen|1.9-15.2
            Raubwild|Altfuchs|1.11-31.1
            Raubwild|Jungfuchs|1.5-31.1
            Raubwild|Steinmarder|16.10-28.2
            Raubwild|Waschbär, Nutria|ganz
            Raubwild|Marderhund, Mink|1.10-31.1
            Wildtauben|Ringeltaube|1.11-20.2
            Wildenten|Stockente|1.9-15.1
            Übriges Federwild|Fasan|1.10-15.1
            Übriges Federwild|Blässhuhn|11.9-20.2
            Ohne Jagdzeit|Feldhase, Dachs, Baummarder, Iltis, Hermelin, Mauswiesel|-
            Ohne Jagdzeit|Rebhuhn, Wildtruthuhn, Waldschnepfe, Türkentaube, alle Gänse, Höckerschwan, übrige Enten, Möwen|-
        """,
        Bundesland.BRANDENBURG to """
            Rotwild|Schmaltiere und Schmalspießer|16.4-15.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-15.1
            Damwild|Schmaltiere und Schmalspießer|16.4-15.1
            Damwild|Hirsche, Alttiere, Kälber|1.8-15.1
            Sikawild|Kälber|1.9-28.2
            Sikawild|Schmalspießer|1.7-28.2
            Sikawild|Schmaltiere|1.7-31.1
            Sikawild|Hirsche, Alttiere|1.9-31.1
            Rehwild|Böcke, Schmalrehe|16.4-15.1
            Rehwild|Ricken, Kitze|1.9-15.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-15.1
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs, Waschbär, Marderhund, Mink|ganz
            Raubwild|Dachs|1.8-31.1
            Raubwild|Steinmarder, Baummarder|1.9-28.2
            Wildtauben|Ringeltaube|1.9-31.1
            Wildtauben|Türkentaube|1.11-20.2
            Gänse und Schwäne|Graugans, Kanadagans|1.8-31.8, 1.11-15.1
            Gänse und Schwäne|Graugans, Kanadagans|!1.9-31.10, !16.1-31.1|nur zur Schadensabwehr auf Ackerkulturen
            Gänse und Schwäne|Nilgans|ganz
            Gänse und Schwäne|Höckerschwan|1.11-20.2
            Wildenten|Stockente|1.9-31.1
            Übriges Federwild|Fasan|1.10-15.1
            Übriges Federwild|Wildtruthahn|15.3-15.5, 1.10-15.1
            Übriges Federwild|Wildtruthenne|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Blässhuhn|11.9-20.2
            Übriges Federwild|Lach-, Sturm-, Silber-, Mantel-, Heringsmöwe|1.9-31.1
            Übriges Federwild|Rabenkrähe, Nebelkrähe, Elster|1.9-31.1
            Ohne Jagdzeit|Muffelwild, Iltis, Hermelin, Mauswiesel|-
            Ohne Jagdzeit|Rebhuhn, Saat-, Ringel-, Blässgans, übrige Enten|-
        """,
        Bundesland.BREMEN to """
            Rotwild|Kälber|1.8-28.2
            Rotwild|Schmalspießer|1.6-28.2
            Rotwild|Schmaltiere|1.6-31.1
            Rotwild|Hirsche, Alttiere|1.8-31.1
            Damwild|Kälber|1.9-28.2
            Damwild|Schmalspießer|1.7-28.2
            Damwild|Schmaltiere|1.7-31.1
            Damwild|Hirsche, Alttiere|1.9-31.1
            Sikawild|Kälber|1.9-28.2
            Sikawild|Schmalspießer|1.7-28.2
            Sikawild|Schmaltiere|1.7-31.1
            Sikawild|Hirsche, Alttiere|1.9-31.1
            Rehwild|Böcke|1.5-15.10
            Rehwild|Schmalrehe, Ricken, Kitze|1.9-31.1
            Muffelwild|alle|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-15.1
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs, Nutria|ganz
            Raubwild|Steinmarder, Baummarder|1.11-31.1
            Raubwild|Iltis, Hermelin|1.9-31.1
            Raubwild|Mauswiesel|1.8-28.2
            Raubwild|Waschbär|16.7-31.3
            Raubwild|Marderhund|1.9-28.2
            Raubwild|junger Waschbär, junger Marderhund|ganz
            Wildtauben|Ringeltaube, Türkentaube|1.11-20.2
            Gänse und Schwäne|Graugans|1.8-31.8, 1.11-15.1
            Gänse und Schwäne|Bläss-, Saat-, Ringel-, Kanadagans|1.11-15.1
            Gänse und Schwäne|Nilgans|1.8-15.1
            Gänse und Schwäne|Höckerschwan|1.11-20.2
            Wildenten|Stockente|1.9-15.1
            Wildenten|Pfeif-, Krick-, Spieß-, Berg-, Samt-, Trauerente|1.10-15.1
            Übriges Federwild|Fasan|1.10-15.1
            Übriges Federwild|Wildtruthahn|15.3-15.5, 1.10-15.1
            Übriges Federwild|Wildtruthenne|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Blässhuhn|11.9-20.2
            Übriges Federwild|Lach-, Sturm-, Silber-, Mantel-, Heringsmöwe|1.10-10.2
            Ohne Jagdzeit|Dachs, Rebhuhn, Reiher-, Tafel-, Knäkente|-
        """,
        Bundesland.HAMBURG to """
            Rotwild|Kälber|1.8-28.2
            Rotwild|Schmaltiere und Schmalspießer|1.6-31.1
            Rotwild|Hirsche, Alttiere|1.8-31.1
            Damwild|Kälber|1.9-28.2
            Damwild|Schmaltiere und Schmalspießer|1.7-31.1
            Damwild|Hirsche, Alttiere|1.9-31.1
            Sikawild|Kälber|1.9-28.2
            Sikawild|Schmaltiere und Schmalspießer|1.7-31.1
            Sikawild|Hirsche, Alttiere|1.9-31.1
            Rehwild|Böcke|1.5-15.10
            Rehwild|Schmalrehe|1.5-15.6, 1.9-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Muffelwild|alle|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-31.12
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs, Waschbär, Marderhund|ganz
            Raubwild|Dachs|16.9-31.10
            Raubwild|Steinmarder|16.10-28.2
            Wildtauben|Ringeltaube|1.11-20.2
            Gänse und Schwäne|Graugans|1.8-31.8, 1.11-15.1
            Gänse und Schwäne|Graugans|!1.9-31.10|nur Bezirk Bergedorf zur Schadensabwehr
            Gänse und Schwäne|Kanadagans|1.11-15.1
            Gänse und Schwäne|Kanadagans|!1.8-31.10|nur Bezirk Bergedorf zur Schadensabwehr
            Gänse und Schwäne|Höckerschwan|!1.11-31.12|nur Bergedorf und Harburg zur Schadensabwehr
            Wildenten|Stockente|1.9-15.1
            Wildenten|Reiherente|1.10-15.1
            Übriges Federwild|Fasanenhahn|16.10-15.1
            Übriges Federwild|Wildtruthahn|15.3-15.5, 1.10-15.1
            Übriges Federwild|Wildtruthenne|1.10-15.1
            Übriges Federwild|Rebhuhn|!1.9-30.11|Jägerschaft verzichtet freiwillig auf die Bejagung
            Übriges Federwild|Waldschnepfe|!16.10-15.1|Jägerschaft verzichtet freiwillig auf die Bejagung
            Übriges Federwild|Rabenkrähe|1.8-20.2
            Ohne Jagdzeit|Baummarder, Iltis, Hermelin, Mauswiesel|-
            Ohne Jagdzeit|Fasanenhenne, Türkentaube, Bläss-, Saat-, Ringel-, Nilgans, übrige Enten, Blässhuhn, Möwen, Elster|-
        """,
        Bundesland.HESSEN to """
            Rotwild|Schmaltiere und Schmalspießer|1.4-31.5, 1.8-31.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Damwild|Schmaltiere und Schmalspießer|1.4-31.5, 1.8-31.1
            Damwild|Hirsche, Alttiere, Kälber|1.9-31.1
            Sikawild|Schmaltiere und Schmalspießer|1.4-31.5, 1.8-31.1
            Sikawild|Hirsche, Alttiere, Kälber|1.9-31.1
            Rehwild|Böcke, Schmalrehe|1.4-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Muffelwild|Jährlingswidder, Schmalschafe|1.4-31.5, 1.8-31.1
            Muffelwild|übrige|1.8-31.1
            Schwarzwild|alle|ganz
            Muntjak|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-31.12
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs, Waschbär, Marderhund, Mink, Nutria, Nasenbär|ganz
            Raubwild|Dachs|1.8-31.12
            Raubwild|Jungdachs|1.6-31.12
            Raubwild|Steinmarder, Baummarder|16.10-28.2
            Raubwild|Iltis, Hermelin, Mauswiesel|1.8-28.2
            Raubwild|Wolfshybride|!ganz|Verwechslungsgefahr mit dem Wolf, Meldepflicht, vorher Behörde fragen
            Wildtauben|Ringeltaube|1.11-10.2
            Wildtauben|junge Ringeltaube|1.7-10.2
            Gänse und Schwäne|Graugans|1.8-15.1|in Vogelschutzgebieten gelten Einschränkungen
            Gänse und Schwäne|Kanadagans|1.8-15.1
            Gänse und Schwäne|Nilgans|ganz
            Gänse und Schwäne|Rostgans|1.9-15.1
            Gänse und Schwäne|junge Rostgans|ganz
            Gänse und Schwäne|Höckerschwan|1.11-31.12
            Wildenten|Stockente|1.9-15.1
            Wildenten|Schwarzkopf-Ruderente|ganz
            Übriges Federwild|Fasanenhahn|1.10-15.1
            Übriges Federwild|Rebhuhn|!1.10-31.10|nur bei ausreichendem Besatz und nach Anzeige
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Blässhuhn|!1.10-15.1|nur bei ausreichendem Besatz
            Übriges Federwild|Rabenkrähe|1.8-15.2
            Übriges Federwild|Elster|1.8-31.1
            Übriges Federwild|Pharaonenibis|ganz
            Ohne Jagdzeit|Goldschakal|-
            Ohne Jagdzeit|Fasanenhenne, Wildtruthuhn, Türkentaube, Bläss-, Saat-, Ringelgans, übrige Enten, Möwen|-
        """,
        Bundesland.MECKLENBURG_VORPOMMERN to """
            Rotwild|Schmaltiere und Schmalspießer|16.4-31.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Damwild|Schmaltiere und Schmalspießer|16.4-31.1
            Damwild|Hirsche, Alttiere, Kälber|1.9-31.1
            Sikawild|Kälber|1.9-28.2
            Sikawild|Schmalspießer|1.7-28.2
            Sikawild|Schmaltiere|1.7-31.1
            Sikawild|Hirsche, Alttiere|1.9-31.1
            Rehwild|Böcke, Schmalrehe|16.4-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Gamswild|alle|1.8-15.12
            Muffelwild|Jährlinge, Schmalschafe|16.4-31.1
            Muffelwild|übrige|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-15.1
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs, Dachs, Steinmarder, Waschbär, Marderhund, Mink, Nutria|ganz
            Raubwild|Baummarder, Hermelin|16.10-28.2
            Raubwild|Iltis|1.8-28.2
            Wildtauben|Ringeltaube, Türkentaube|1.11-20.2
            Gänse und Schwäne|Graugans|1.8-31.8, 1.11-15.1
            Gänse und Schwäne|Blässgans, Kanadagans|1.11-15.1
            Gänse und Schwäne|Graugans, Blässgans, Kanadagans|!15.9-31.10|nur auf neu bestellten Flächen
            Gänse und Schwäne|Nilgans|1.8-15.1
            Gänse und Schwäne|Höckerschwan|1.11-20.2
            Wildenten|Stockente|1.9-15.1
            Wildenten|Pfeif-, Krick-, Spieß-, Tafelente|1.10-15.1
            Übriges Federwild|Fasan|1.10-15.1
            Übriges Federwild|Wildtruthahn|15.3-15.5, 1.10-15.1
            Übriges Federwild|Wildtruthenne|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-31.12
            Übriges Federwild|Blässhuhn|11.9-20.2
            Übriges Federwild|Lach-, Sturm-, Silber-, Mantel-, Heringsmöwe|1.10-10.2
            Übriges Federwild|Rabenkrähe, Nebelkrähe, Elster|1.8-20.2
            Übriges Federwild|Nandu ab zwei Jahren|1.11-31.3
            Übriges Federwild|Nandu, Küken und Jährlinge|ganz
            Ohne Jagdzeit|Mauswiesel, Rebhuhn, Saat-, Ringelgans, Berg-, Reiher-, Samt-, Trauerente|-
        """,
        Bundesland.NIEDERSACHSEN to """
            Rotwild|Schmaltiere und Schmalspießer|1.4-15.5, 1.8-31.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Damwild|Schmaltiere und Schmalspießer|1.4-15.5, 1.8-31.1
            Damwild|Hirsche|1.8-31.1
            Damwild|Alttiere, Kälber|1.9-31.1
            Sikawild|Hirsche, Schmaltiere, Schmalspießer|1.8-31.1
            Sikawild|Alttiere, Kälber|1.9-31.1
            Rehwild|Böcke|1.4-31.1
            Rehwild|Schmalrehe|1.4-15.5, 1.9-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Muffelwild|alle|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-31.12
            Hase und Kaninchen|Wildkaninchen|1.10-15.2
            Hase und Kaninchen|Jungkaninchen|ganz
            Raubwild|Fuchs|16.6-28.2
            Raubwild|Dachs|1.8-31.1
            Raubwild|Steinmarder, Baummarder|16.9-28.2
            Raubwild|Iltis, Hermelin|1.8-28.2
            Raubwild|Waschbär|16.7-31.3
            Raubwild|Marderhund|1.9-28.2
            Raubwild|Mink|1.8-28.2
            Raubwild|Jungfuchs, Jungdachs, junger Waschbär, Marderhund und Mink|ganz
            Raubwild|Nutria|ganz
            Wildtauben|Ringeltaube|1.11-20.2
            Wildtauben|Ringeltaube|!21.2-31.3, !20.8-31.10|nur zur Schadensabwehr
            Wildtauben|junge Ringeltaube|1.4-20.2
            Wildtauben|junge Ringeltaube|!21.2-31.3|nur zur Schadensabwehr
            Wildtauben|Türkentaube|1.11-31.12
            Gänse und Schwäne|Graugans, Kanadagans|16.7-15.2|in Vogelschutzgebieten nur bis 30. November
            Gänse und Schwäne|Nilgans|16.7-31.1
            Gänse und Schwäne|junge Nilgans|ganz
            Gänse und Schwäne|Nonnengans|!1.8-15.1|nur unter den Bedingungen der Verordnung
            Gänse und Schwäne|Höckerschwan|!1.11-20.2|nur unter den Bedingungen der Verordnung
            Wildenten|Stockente|1.9-15.1
            Wildenten|Pfeifente, Krickente|1.10-15.1
            Übriges Federwild|Rebhuhn|16.9-30.11
            Übriges Federwild|Fasan|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-31.12
            Übriges Federwild|Blässhuhn|11.9-20.2
            Übriges Federwild|Silbermöwe|1.10-10.2
            Übriges Federwild|Rabenkrähe|1.8-20.2
            Übriges Federwild|Elster|1.8-28.2
            Ohne Jagdzeit|Mauswiesel, Goldschakal|-
            Ohne Jagdzeit|Wildtruthuhn, Bläss-, Saat-, Ringelgans, übrige Enten, übrige Möwen|-
        """,
        Bundesland.NORDRHEIN_WESTFALEN to """
            Rotwild|Schmaltiere und Schmalspießer|1.5-31.5, 1.8-31.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Damwild|Schmaltiere und Schmalspießer|1.5-31.5, 1.8-31.1
            Damwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Sikawild|Schmaltiere und Schmalspießer|1.5-31.5, 1.8-31.1
            Sikawild|Hirsche, Alttiere, Kälber|1.8-31.1
            Rehwild|Böcke|1.5-31.1
            Rehwild|Schmalrehe|1.5-31.5, 1.9-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Muffelwild|alle|1.8-31.1
            Schwarzwild|Frischlinge|ganz
            Schwarzwild|übrige|1.8-31.1
            Schwarzwild|übrige|1.2-31.7|befristet freigegeben bis 31. Januar 2028|20280131
            Hase und Kaninchen|Feldhase|16.10-31.12
            Hase und Kaninchen|Wildkaninchen|16.10-28.2
            Hase und Kaninchen|Jungkaninchen|ganz
            Raubwild|Fuchs|16.7-28.2
            Raubwild|Dachs|1.9-31.12
            Raubwild|Steinmarder, Iltis, Mink|16.10-28.2
            Raubwild|Hermelin|1.9-28.2
            Raubwild|Waschbär|1.8-28.2
            Raubwild|Marderhund|1.9-28.2
            Raubwild|Jungfuchs, Jungdachs, junger Waschbär und Marderhund|ganz
            Wildtauben|Ringeltaube|1.11-20.2
            Gänse und Schwäne|Graugans, Kanadagans, Nilgans|16.7-31.1|vom 15. Oktober bis 31. Januar geschont am Unteren Niederrhein und in der Weseraue
            Gänse und Schwäne|junge Nilgans|ganz
            Gänse und Schwäne|Höckerschwan|1.11-20.2
            Wildenten|Stockente|16.9-15.1
            Übriges Federwild|Fasan|16.10-15.1
            Übriges Federwild|Wildtruthahn|16.3-30.4
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Rabenkrähe|1.8-10.3
            Übriges Federwild|Elster|1.8-28.2
            Ohne Jagdzeit|Rebhuhn|-|geschont bis 31. Dezember 2027
            Ohne Jagdzeit|Baummarder, Mauswiesel, Türkentaube, übriges Federwild|-
        """,
        Bundesland.RHEINLAND_PFALZ to """
            Rotwild|Schmaltiere und Schmalspießer|1.5-31.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Damwild|Schmaltiere und Schmalspießer|1.5-31.1
            Damwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Sikawild|alle|ganz
            Rehwild|Böcke, Schmalrehe|1.5-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Muffelwild|Jährlinge, Schmalschafe|1.5-31.1
            Muffelwild|übrige|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-31.12
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs|1.8-28.2
            Raubwild|Jungfuchs|!1.3-31.7|nur unter den Bedingungen der Verordnung
            Raubwild|Dachs|1.8-31.12
            Raubwild|Jungdachs|!1.1-31.7|nur unter den Bedingungen der Verordnung
            Raubwild|Steinmarder, Baummarder, Hermelin|1.8-28.2
            Raubwild|Waschbär, Marderhund|1.8-28.2
            Raubwild|junger Waschbär, junger Marderhund|ganz
            Wildtauben|Ringeltaube|1.11-20.2
            Gänse und Schwäne|Graugans|1.8-31.8, 1.11-15.1
            Gänse und Schwäne|Graugans|!1.9-31.10|nur zur Schadensabwehr
            Gänse und Schwäne|Kanadagans, Nilgans|1.11-15.1
            Gänse und Schwäne|Kanadagans, Nilgans|!1.9-31.10|nur zur Schadensabwehr
            Wildenten|Stockente|1.9-15.1
            Übriges Federwild|Rebhuhn|!1.9-31.10|nur unter den Bedingungen der Verordnung
            Übriges Federwild|Fasan, Wildtruthuhn|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Blässhuhn|11.9-15.1
            Übriges Federwild|Rabenkrähe, Elster|1.8-20.2
            Ohne Jagdzeit|Iltis, Türkentaube, Höckerschwan, Saat-, Bläss-, Ringelgans, übrige Enten, Möwen, Graureiher|-
        """,
        Bundesland.SAARLAND to """
            Rotwild|Schmaltiere und Schmalspießer|1.6-31.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Damwild|Schmaltiere und Schmalspießer|1.7-31.1
            Damwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Rehwild|Böcke|1.4-31.1
            Rehwild|Schmalrehe|1.4-15.5, 1.9-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Muffelwild|alle|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-31.12
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs, Marderhund, Mink|1.7-28.2
            Raubwild|Waschbär, Nutria|ganz
            Raubwild|Dachs|1.8-31.1
            Raubwild|Steinmarder, Baummarder, Hermelin|16.10-28.2
            Wildtauben|Ringeltaube|1.9-20.2
            Gänse und Schwäne|Graugans|1.8-31.8, 1.11-15.1
            Gänse und Schwäne|Saatgans|1.11-15.1
            Gänse und Schwäne|Nilgans, Kanadagans, Streifengans|1.8-15.1
            Wildenten|Stockente|1.9-15.1
            Übriges Federwild|Rebhuhn|1.9-15.12
            Übriges Federwild|Fasan|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Ohne Jagdzeit|Iltis, Mauswiesel, Türkentaube, übrige Enten, Blässhuhn|-
        """,
        Bundesland.SACHSEN to """
            Rotwild|alle|1.8-31.1
            Damwild|alle|1.8-31.1
            Damwild|alle|!1.2-31.7|nur im Nationalpark Sächsische Schweiz
            Sikawild|alle|1.8-31.1
            Rehwild|Böcke, Schmalrehe|16.4-31.1
            Rehwild|Ricken, Kitze|1.8-31.1
            Gamswild|alle|1.8-31.1
            Muffelwild|alle|1.8-31.1
            Muffelwild|alle|!1.2-31.7|nur im Nationalpark Sächsische Schweiz
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-15.1
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs, Dachs, Waschbär, Marderhund, Mink, Nutria|ganz
            Raubwild|Steinmarder, Baummarder|16.10-28.2
            Raubwild|Iltis, Hermelin|1.8-28.2
            Wildtauben|Ringeltaube, Türkentaube|1.11-20.2
            Gänse und Schwäne|Graugans, Nilgans|1.8-31.1
            Gänse und Schwäne|Bläss-, Saat-, Ringel-, Kanadagans|1.11-15.1
            Gänse und Schwäne|Höckerschwan|1.11-20.2
            Wildenten|Stockente|1.9-15.1
            Wildenten|Pfeif-, Spieß-, Berg-, Reiher-, Tafel-, Samt-, Trauerente|1.10-15.1
            Übriges Federwild|Fasan|1.10-15.1
            Übriges Federwild|Wildtruthahn|15.3-15.5, 1.10-15.1
            Übriges Federwild|Wildtruthenne|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Blässhuhn|11.9-20.2
            Übriges Federwild|Lach-, Sturm-, Silber-, Mantel-, Heringsmöwe|1.10-10.2
            Übriges Federwild|Rabenkrähe, Nebelkrähe, Elster|1.8-15.3
            Übriges Federwild|Graureiher|!16.8-31.1|nur an Fischereianlagen (200 m) und solange das Kontingent reicht
            Ohne Jagdzeit|Mauswiesel, Rebhuhn, Krickente, Eichelhäher|-
        """,
        Bundesland.SACHSEN_ANHALT to """
            Rotwild|Schmaltiere und Schmalspießer|15.4-15.6, 1.8-31.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Damwild|Schmaltiere und Schmalspießer|15.4-15.6, 1.9-31.1
            Damwild|Hirsche, Alttiere, Kälber|1.9-31.1
            Sikawild|alle|ganz
            Rehwild|Böcke|1.5-15.10
            Rehwild|Schmalrehe|1.5-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Gamswild|alle|1.8-15.12
            Muffelwild|alle|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase|1.10-15.1
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs|1.8-28.2
            Raubwild|Jungfuchs, Waschbär, Marderhund, Mink, Nutria|ganz
            Raubwild|Dachs|1.8-28.2
            Raubwild|Steinmarder, Baummarder, Hermelin|16.10-28.2
            Wildtauben|Ringeltaube|20.8-31.3
            Wildtauben|junge Ringeltaube|ganz
            Gänse und Schwäne|Graugans, Kanadagans|1.8-15.1
            Gänse und Schwäne|Bläss-, Saat-, Ringelgans|1.11-15.1
            Gänse und Schwäne|Bläss-, Saat-, Ringelgans|!1.9-31.10|nur zur Schadensabwehr
            Gänse und Schwäne|Nilgans|ganz
            Gänse und Schwäne|Höckerschwan|1.11-20.2
            Wildenten|Stockente|1.9-15.1
            Wildenten|Pfeif-, Krick-, Spieß-, Berg-, Reiher-, Tafel-, Samt-, Trauerente|1.10-15.1
            Übriges Federwild|Rebhuhn|1.9-15.12
            Übriges Federwild|Fasan|1.10-15.1
            Übriges Federwild|Wildtruthahn|15.3-15.5, 1.10-15.1
            Übriges Federwild|Wildtruthenne|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Blässhuhn|11.9-20.2
            Übriges Federwild|Lach-, Sturm-, Silber-, Mantel-, Heringsmöwe|1.10-10.2
            Übriges Federwild|Rabenkrähe, Nebelkrähe, Elster|16.7-28.2
            Ohne Jagdzeit|Iltis, Mauswiesel, Türkentaube|-
        """,
        Bundesland.SCHLESWIG_HOLSTEIN to """
            Rotwild|Schmalspießer|1.5-31.1
            Rotwild|Schmaltiere|1.5-31.5, 1.8-31.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-31.1
            Damwild|Schmalspießer|1.5-31.1
            Damwild|Schmaltiere|1.5-31.5, 1.9-31.1
            Damwild|Hirsche, Alttiere, Kälber|1.9-31.1
            Sikawild|Schmalspießer|1.5-31.1
            Sikawild|Schmaltiere|1.5-31.5, 1.9-31.1
            Sikawild|Hirsche, Alttiere, Kälber|1.9-31.1
            Rehwild|Böcke|1.5-31.1
            Rehwild|Schmalrehe|1.5-31.5, 1.9-31.1
            Rehwild|Ricken, Kitze|1.9-31.1
            Muffelwild|alle|1.8-31.1
            Schwarzwild|alle|ganz
            Hase und Kaninchen|Feldhase, Wildkaninchen|1.10-31.12
            Hase und Kaninchen|Wildkaninchen|!1.1-30.9|nur auf Deichen und Warften
            Raubwild|Fuchs|1.7-28.2
            Raubwild|Fuchs|!1.3-30.6|nur auf Deichen und Warften
            Raubwild|Jungfuchs|ganz
            Raubwild|Dachs|1.8-31.1
            Raubwild|Dachs|!1.2-31.7|nur auf Deichen und Warften
            Raubwild|Steinmarder, Baummarder, Iltis, Hermelin, Mauswiesel|16.10-28.2
            Raubwild|Waschbär, Marderhund, Mink, Nutria|ganz
            Wildtauben|Ringeltaube|1.11-31.1
            Gänse und Schwäne|Graugans, Kanadagans, Nilgans|16.7-31.1
            Gänse und Schwäne|Nonnengans|!1.10-28.2|nur unter den Bedingungen der Verordnung
            Wildenten|Stockente|1.9-15.1
            Wildenten|Pfeif-, Krick-, Reiherente|1.10-15.1
            Übriges Federwild|Fasanenhahn|1.10-15.1
            Übriges Federwild|Wildtruthahn|15.3-15.5, 1.10-15.1
            Übriges Federwild|Wildtruthenne|1.10-15.1
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Silbermöwe|1.10-10.2
            Übriges Federwild|Rabenkrähe|1.8-28.2
            Ohne Jagdzeit|Rebhuhn, Fasanenhenne, Türkentaube, Höckerschwan, Blässhuhn|-
            Ohne Jagdzeit|Ringel-, Bläss-, Saatgans, übrige Enten, übrige Möwen, Elster, Nebelkrähe|-
        """,
        Bundesland.THUERINGEN to """
            Rotwild|Schmaltiere und Schmalspießer|16.6-15.1
            Rotwild|Hirsche, Alttiere, Kälber|1.8-15.1
            Damwild|alle|1.9-15.1
            Sikawild|Kälber|1.9-28.2
            Sikawild|Schmalspießer|1.7-28.2
            Sikawild|Schmaltiere|1.7-31.1
            Sikawild|Hirsche, Alttiere|1.9-31.1
            Rehwild|Böcke|1.5-15.10
            Rehwild|Böcke|!16.10-15.1|nur auf Gesellschaftsjagden
            Rehwild|Schmalrehe|1.5-15.1
            Rehwild|Ricken, Kitze|1.9-15.1
            Muffelwild|Widder|1.8-31.3
            Muffelwild|Schafe, Lämmer|1.8-15.1
            Schwarzwild|alle außer Bachen ab zwei Jahren|ganz
            Schwarzwild|Bachen ab zwei Jahren|1.7-31.1
            Schwarzwild|Bachen ab zwei Jahren|1.2-30.6|befristet freigegeben bis 31. März 2027, nicht in befriedeten Bezirken|20270331
            Hase und Kaninchen|Feldhase|1.10-31.12
            Hase und Kaninchen|Wildkaninchen|ganz
            Raubwild|Fuchs, Waschbär, Marderhund, Mink, Nutria|ganz
            Raubwild|Dachs|1.8-15.1
            Raubwild|Steinmarder|16.10-28.2
            Raubwild|Iltis, Hermelin|1.9-28.2
            Wildtauben|Ringeltaube, Türkentaube|1.11-20.2
            Gänse und Schwäne|Blässgans, Saatgans|1.11-15.1
            Gänse und Schwäne|Nilgans|ganz
            Wildenten|Stockente|1.9-15.1
            Übriges Federwild|Fasanenhahn|1.10-31.12
            Übriges Federwild|Rebhuhn|1.10-30.11
            Übriges Federwild|Waldschnepfe|16.10-15.1
            Übriges Federwild|Blässhuhn|11.9-20.2
            Übriges Federwild|Lachmöwe|1.10-10.2
            Übriges Federwild|Rabenkrähe, Elster|1.8-15.2
            Übriges Federwild|Graureiher|!1.8-31.1|nur im Umkreis von 100 m um Fischgewässer
            Ohne Jagdzeit|Baummarder, Mauswiesel, Fasanenhenne, Wildtruthuhn, Höckerschwan|-
            Ohne Jagdzeit|Grau-, Kanada-, Ringelgans, übrige Enten, übrige Möwen, Kolkrabe|-
        """
    )
}
