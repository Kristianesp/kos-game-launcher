package com.kos.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Idiomas de la interfaz, en el mismo orden que las traducciones de [S]. */
enum class Lang(val code: String, val label: String) {
    En("en", "English"), Es("es", "Español"), Fr("fr", "Français"), De("de", "Deutsch"), It("it", "Italiano"), Pt("pt", "Português")
}

object I18n {
    /** Idioma elegido en ajustes, o null para seguir al del sistema. */
    var choice by mutableStateOf<Lang?>(null)

    val lang: Lang
        get() = choice ?: Lang.entries.firstOrNull { it.code == Locale.getDefault().language } ?: Lang.En
}

/** Textos de la interfaz. Los huecos {0} y {1} se rellenan con [S.s]. */
enum class S(private vararg val t: String) {
    SORT_NAME("A–Z", "A–Z", "A–Z", "A–Z", "A–Z", "A–Z"),
    SORT_FAVORITES("Favourites first", "Favoritos primero", "Favoris d'abord", "Favoriten zuerst", "Prima i preferiti", "Favoritos primeiro"),
    SORT_RECENT("Recent", "Recientes", "Récents", "Zuletzt gespielt", "Recenti", "Recentes"),
    GAME_ORDER("Game order", "Orden de los juegos", "Ordre des jeux", "Spielreihenfolge", "Ordine dei giochi", "Ordem dos jogos"),

    FILTER_NONE("None", "Ninguno", "Aucun", "Keiner", "Nessuno", "Nenhum"),
    FRAME_ORIGINAL("Original", "Original", "Original", "Original", "Originale", "Original"),
    FRAME_INTEGER("Pixel perfect", "Píxel perfecto", "Pixel perfect", "Pixelgenau", "Pixel perfect", "Pixel perfeito"),
    FRAME_BEZEL("Pixel perfect with bezel", "Píxel perfecto con marco", "Pixel perfect avec cadre", "Pixelgenau mit Rahmen", "Pixel perfect con cornice", "Pixel perfeito com moldura"),
    FRAME_STRETCH("Stretched to full screen", "Estirada a toda la pantalla", "Étirée en plein écran", "Auf Vollbild gestreckt", "Estesa a tutto schermo", "Esticada ao ecrã inteiro"),

    CARD_TEXT("Text", "Texto", "Texte", "Text", "Testo", "Texto"),
    CARD_LOGO("Console logo", "Logo de la consola", "Logo de la console", "Konsolenlogo", "Logo della console", "Logótipo da consola"),
    CARD_CONTROLLER("Controller", "Mando", "Manette", "Controller", "Controller", "Comando"),
    CARD_CONSOLE("Console", "Consola", "Console", "Konsole", "Console", "Consola"),

    SETTINGS("SETTINGS", "AJUSTES", "RÉGLAGES", "EINSTELLUNGEN", "IMPOSTAZIONI", "DEFINIÇÕES"),
    EMULATOR("Emulator", "Emulador", "Émulateur", "Emulator", "Emulatore", "Emulador"),
    NOT_INSTALLED("not installed", "no instalado", "non installé", "nicht installiert", "non installato", "não instalado"),
    EMULATOR_MISSING("{0} is not installed", "{0} no está instalado", "{0} n'est pas installé", "{0} ist nicht installiert", "{0} non è installato", "{0} não está instalado"),
    ONLY_EMULATOR(
        "{0} has no other emulator to choose", "{0} no tiene otro emulador para elegir", "{0} n'a pas d'autre émulateur au choix",
        "Für {0} gibt es keinen anderen Emulator", "{0} non ha altri emulatori tra cui scegliere", "{0} não tem outro emulador para escolher",
    ),
    CORE_HINT(
        "Did it stay black? The «{0}» core or a BIOS is probably missing. In RetroArch: Load Core → Download a Core",
        "¿Se quedó en negro? Seguramente falta el núcleo «{0}» o una BIOS. En RetroArch: Cargar núcleo → Descargar un núcleo",
        "Écran noir ? Il manque sans doute le cœur « {0} » ou un BIOS. Dans RetroArch : Charger un cœur → Télécharger un cœur",
        "Schwarzer Bildschirm? Wahrscheinlich fehlt der Core «{0}» oder ein BIOS. In RetroArch: Core laden → Core herunterladen",
        "Schermo nero? Probabilmente manca il core «{0}» o un BIOS. In RetroArch: Carica core → Scarica un core",
        "Ficou a preto? Provavelmente falta o núcleo «{0}» ou uma BIOS. No RetroArch: Carregar núcleo → Transferir um núcleo",
    ),
    FILTER("Filter", "Filtro", "Filtre", "Filter", "Filtro", "Filtro"),
    FRAMING("Framing", "Encuadre", "Cadrage", "Bildformat", "Inquadratura", "Enquadramento"),
    SYSTEM_CARDS("System cards", "Tarjetas de sistema", "Cartes des systèmes", "Systemkarten", "Schede dei sistemi", "Cartões de sistema"),
    COVERS("Covers", "Carátulas", "Jaquettes", "Cover", "Copertine", "Capas"),
    COVERS_MEDIA("Cartridge or disc", "Cartucho o disco", "Cartouche ou disque", "Modul oder Disc", "Cartuccia o disco", "Cartucho ou disco"),
    BEZELS("Bezels", "Marcos", "Cadres", "Rahmen", "Cornici", "Molduras"),
    BEZEL_COLOR("Coloured", "Con color", "En couleur", "Farbig", "A colori", "Com cor"),
    BEZEL_BLACK("Pure black (OLED)", "Negro puro (OLED)", "Noir pur (OLED)", "Reines Schwarz (OLED)", "Nero puro (OLED)", "Preto puro (OLED)"),
    LANGUAGE("Language", "Idioma", "Langue", "Sprache", "Lingua", "Idioma"),
    BUTTON_LEGEND("Button legend", "Leyenda de botones", "Légende des boutons", "Tastenlegende", "Legenda dei tasti", "Legenda dos botões"),
    MEDIA_CROP("Fill the cartridge label", "Llenar la etiqueta del cartucho", "Remplir l'étiquette de la cartouche", "Moduletikett ausfüllen", "Riempi l'etichetta della cartuccia", "Preencher a etiqueta do cartucho"),
    MEDIA_CROP_ON("Yes, cropping the cover", "Sí, recortando la carátula", "Oui, en rognant la jaquette", "Ja, Cover zuschneiden", "Sì, ritagliando la copertina", "Sim, recortando a capa"),
    MEDIA_CROP_OFF("No, whole cover", "No, carátula entera", "Non, jaquette entière", "Nein, ganzes Cover", "No, copertina intera", "Não, capa inteira"),
    MEDIA_TURN("Cartridge position", "Posición del cartucho", "Position de la cartouche", "Lage des Moduls", "Posizione della cartuccia", "Posição do cartucho"),
    MEDIA_TURN_UP("Upright", "De pie", "Debout", "Hochkant", "In piedi", "De pé"),
    MEDIA_TURN_FLAT("Original (lying)", "Original (tumbado)", "Originale (couchée)", "Original (liegend)", "Originale (sdraiata)", "Original (deitado)"),
    SHOWN("Shown", "Visible", "Visible", "Sichtbar", "Visibile", "Visível"),
    HIDDEN("Hidden", "Oculta", "Masquée", "Ausgeblendet", "Nascosta", "Oculta"),
    AUTOMATIC("Automatic", "Automático", "Automatique", "Automatisch", "Automatica", "Automático"),

    HINTS_SETTINGS(
        "↑ ↓  Choose     ← →  Change     B  Close", "↑ ↓  Elegir     ← →  Cambiar     B  Cerrar", "↑ ↓  Choisir     ← →  Modifier     B  Fermer",
        "↑ ↓  Wählen     ← →  Ändern     B  Schließen", "↑ ↓  Scegli     ← →  Cambia     B  Chiudi", "↑ ↓  Escolher     ← →  Alterar     B  Fechar",
    ),
    HINTS_SYSTEMS(
        "A  Open     L1 / R1  Jump     X  Rescan     Y  Filters     SELECT  Music     START  Settings",
        "A  Abrir     L1 / R1  Saltar     X  Volver a buscar     Y  Filtros     SELECT  Música     START  Ajustes",
        "A  Ouvrir     L1 / R1  Sauter     X  Actualiser     Y  Filtres     SELECT  Musique     START  Réglages",
        "A  Öffnen     L1 / R1  Springen     X  Neu suchen     Y  Filter     SELECT  Musik     START  Einstellungen",
        "A  Apri     L1 / R1  Salta     X  Aggiorna     Y  Filtri     SELECT  Musica     START  Impostazioni",
        "A  Abrir     L1 / R1  Saltar     X  Atualizar     Y  Filtros     SELECT  Música     START  Definições",
    ),
    HINTS_GAMES(
        "A  Play     B  Back     X  Covers     Y  View     SELECT  Favourite     START  Settings",
        "A  Jugar     B  Atrás     X  Carátulas     Y  Vista     SELECT  Favorito     START  Ajustes",
        "A  Jouer     B  Retour     X  Jaquettes     Y  Vue     SELECT  Favori     START  Réglages",
        "A  Spielen     B  Zurück     X  Cover     Y  Ansicht     SELECT  Favorit     START  Einstellungen",
        "A  Gioca     B  Indietro     X  Copertine     Y  Vista     SELECT  Preferito     START  Impostazioni",
        "A  Jogar     B  Voltar     X  Capas     Y  Vista     SELECT  Favorito     START  Definições",
    ),
    HINTS_MUSIC(
        "A  Play     ← →  Track     X  Shuffle     Y  Rescan     START  EQ     B  Back",
        "A  Reproducir     ← →  Canción     X  Aleatorio     Y  Buscar     START  EQ     B  Atrás",
        "A  Lecture     ← →  Morceau     X  Aléatoire     Y  Actualiser     START  EQ     B  Retour",
        "A  Wiedergabe     ← →  Titel     X  Zufall     Y  Neu suchen     START  EQ     B  Zurück",
        "A  Riproduci     ← →  Brano     X  Casuale     Y  Aggiorna     START  EQ     B  Indietro",
        "A  Reproduzir     ← →  Faixa     X  Aleatório     Y  Atualizar     START  EQ     B  Voltar",
    ),
    HINTS_EQ(
        "L R  Preset     ← →  Band     ↑ ↓  Gain     B  Close", "L R  Preajuste     ← →  Banda     ↑ ↓  Ganancia     B  Cerrar",
        "L R  Préréglage     ← →  Bande     ↑ ↓  Gain     B  Fermer", "L R  Voreinstellung     ← →  Band     ↑ ↓  Pegel     B  Schließen",
        "L R  Preset     ← →  Banda     ↑ ↓  Guadagno     B  Chiudi", "L R  Predefinição     ← →  Banda     ↑ ↓  Ganho     B  Fechar",
    ),
    IN_GAME_MENU("In-game menu", "Menú en el juego", "Menu en jeu", "Spielmenü", "Menu di gioco", "Menu no jogo"),
    IN_GAME_ENABLE("Turn on…", "Activar…", "Activer…", "Aktivieren…", "Attiva…", "Ativar…"),
    IN_GAME_HOW(
        "Turn on «K'Os» in this list to use SELECT + START inside games", "Activa «K'Os» en esta lista para usar SELECT + START dentro de los juegos",
        "Activez « K'Os » dans cette liste pour utiliser SELECT + START dans les jeux", "Aktiviere «K'Os» in dieser Liste, um SELECT + START in Spielen zu nutzen",
        "Attiva «K'Os» in questo elenco per usare SELECT + START nei giochi", "Ativa «K'Os» nesta lista para usar SELECT + START nos jogos",
    ),
    IN_GAME_READY(
        "In a game, SELECT + START opens the menu; hold them to exit", "En un juego, SELECT + START abre el menú; mantenlos para salir",
        "En jeu, SELECT + START ouvre le menu ; maintenez-les pour quitter", "Im Spiel öffnet SELECT + START das Menü; gedrückt halten zum Beenden",
        "In gioco, SELECT + START apre il menu; tienili premuti per uscire", "Num jogo, SELECT + START abre o menu; mantém-nos para sair",
    ),
    MENU_CONTINUE("Continue", "Continuar", "Continuer", "Fortsetzen", "Continua", "Continuar"),
    MENU_RESTART("Restart game", "Reiniciar juego", "Redémarrer le jeu", "Spiel neu starten", "Riavvia il gioco", "Reiniciar jogo"),
    MENU_SAVE("Save state", "Guardar estado", "Sauvegarder l'état", "Stand speichern", "Salva stato", "Guardar estado"),
    MENU_LOAD("Load state", "Cargar estado", "Charger l'état", "Stand laden", "Carica stato", "Carregar estado"),
    MENU_APPLY("Apply changes", "Aplicar cambios", "Appliquer les changements", "Änderungen anwenden", "Applica modifiche", "Aplicar alterações"),
    MENU_EXIT("Exit to K'Os", "Salir a K'Os", "Quitter vers K'Os", "Zurück zu K'Os", "Esci a K'Os", "Sair para o K'Os"),
    MENU_CHANGES(
        "Applying reopens the game where you left it", "Al aplicar, el juego se reabre donde lo dejaste", "Appliquer rouvre le jeu là où vous l'avez laissé",
        "Beim Anwenden öffnet sich das Spiel an derselben Stelle neu", "Applicando, il gioco si riapre dove l'hai lasciato", "Ao aplicar, o jogo reabre onde o deixaste",
    ),
    MENU_LIVE(
        "Applied when you return to the game", "Se aplica al volver al juego", "Appliqué au retour dans le jeu",
        "Wird bei der Rückkehr ins Spiel angewendet", "Si applica tornando al gioco", "Aplica-se ao voltar ao jogo",
    ),
    HINTS_STATES(
        "SELECT + R1  Save state     SELECT + L1  Load state", "SELECT + R1  Guardar estado     SELECT + L1  Cargar estado",
        "SELECT + R1  Sauvegarder     SELECT + L1  Charger", "SELECT + R1  Speichern     SELECT + L1  Laden",
        "SELECT + R1  Salva stato     SELECT + L1  Carica stato", "SELECT + R1  Guardar estado     SELECT + L1  Carregar estado",
    ),
    HINTS_MENU(
        "↑ ↓  Choose     A  Accept     B  Continue", "↑ ↓  Elegir     A  Aceptar     B  Continuar", "↑ ↓  Choisir     A  Valider     B  Continuer",
        "↑ ↓  Wählen     A  OK     B  Fortsetzen", "↑ ↓  Scegli     A  Conferma     B  Continua", "↑ ↓  Escolher     A  Aceitar     B  Continuar",
    ),
    UPDATE("Update", "Actualización", "Mise à jour", "Aktualisierung", "Aggiornamento", "Atualização"),
    UPDATE_CHECK("Check", "Buscar", "Rechercher", "Suchen", "Cerca", "Procurar"),
    UPDATE_CHECKING("Checking…", "Buscando…", "Recherche…", "Suche…", "Ricerca…", "A procurar…"),
    UPDATE_NONE("Up to date", "Al día", "À jour", "Aktuell", "Aggiornata", "Atualizada"),
    UPDATE_INSTALL("Install {0}", "Instalar {0}", "Installer {0}", "{0} installieren", "Installa {0}", "Instalar {0}"),
    UPDATE_DOWNLOADING("Downloading {0} %", "Descargando {0} %", "Téléchargement {0} %", "Lade herunter {0} %", "Download {0} %", "A transferir {0} %"),
    UPDATE_AVAILABLE(
        "Version {0} available: START → Update", "Versión {0} disponible: START → Actualización", "Version {0} disponible : START → Mise à jour",
        "Version {0} verfügbar: START → Aktualisierung", "Versione {0} disponibile: START → Aggiornamento", "Versão {0} disponível: START → Atualização",
    ),
    UPDATE_OFFLINE("No connection", "Sin conexión", "Pas de connexion", "Keine Verbindung", "Nessuna connessione", "Sem ligação"),
    UPDATE_FAILED(
        "The update could not be installed", "No se pudo instalar la actualización", "La mise à jour n'a pas pu être installée",
        "Das Update konnte nicht installiert werden", "Impossibile installare l'aggiornamento", "Não foi possível instalar a atualização",
    ),
    EQUALIZER("EQUALIZER", "ECUALIZADOR", "ÉGALISEUR", "EQUALIZER", "EQUALIZZATORE", "EQUALIZADOR"),
    EQ_FLAT("Flat", "Plano", "Neutre", "Neutral", "Piatto", "Plano"),
    EQ_BASS("Bass boost", "Graves", "Basses", "Bässe", "Bassi", "Graves"),
    EQ_TREBLE("Treble boost", "Agudos", "Aigus", "Höhen", "Alti", "Agudos"),
    EQ_ELECTRONIC("Electronic", "Electrónica", "Électro", "Elektro", "Elettronica", "Eletrónica"),
    EQ_VOCAL("Vocal", "Voces", "Voix", "Stimme", "Voce", "Vozes"),
    EQ_MANUAL("Manual", "Manual", "Manuel", "Manuell", "Manuale", "Manual"),

    NEED_ACCESS("K'Os needs to read your games", "K'Os necesita leer tus juegos", "K'Os doit lire vos jeux", "K'Os muss deine Spiele lesen", "K'Os deve leggere i tuoi giochi", "O K'Os precisa de ler os teus jogos"),
    NEED_ACCESS_HOW(
        "Press A and enable «Allow access to all files»", "Pulsa A y activa «Permitir acceso a todos los archivos»",
        "Appuyez sur A et activez « Autoriser l'accès à tous les fichiers »", "Drücke A und aktiviere «Zugriff auf alle Dateien erlauben»",
        "Premi A e attiva «Consenti l'accesso a tutti i file»", "Prime A e ativa «Permitir acesso a todos os ficheiros»",
    ),
    SEARCHING_GAMES("Looking for games…", "Buscando juegos…", "Recherche des jeux…", "Spiele werden gesucht…", "Ricerca dei giochi…", "A procurar jogos…"),
    NO_GAMES("No games", "No hay juegos", "Aucun jeu", "Keine Spiele", "Nessun gioco", "Sem jogos"),
    NO_GAMES_HOW(
        "I can't find a «Roms» folder with systems. Press X to search again", "No encuentro una carpeta «Roms» con sistemas. Pulsa X para volver a buscar",
        "Aucun dossier « Roms » avec des systèmes. Appuyez sur X pour relancer la recherche", "Kein «Roms»-Ordner mit Systemen gefunden. Drücke X, um erneut zu suchen",
        "Non trovo una cartella «Roms» con dei sistemi. Premi X per cercare di nuovo", "Não encontro uma pasta «Roms» com sistemas. Prime X para procurar de novo",
    ),
    GAMES_COUNT("{0} games", "{0} juegos", "{0} jeux", "{0} Spiele", "{0} giochi", "{0} jogos"),

    NO_FOLDER_ACCESS(
        "Without access to the folder I can't open this emulator", "Sin acceso a la carpeta no puedo abrir este emulador",
        "Sans accès au dossier, impossible d'ouvrir cet émulateur", "Ohne Zugriff auf den Ordner kann ich diesen Emulator nicht öffnen",
        "Senza accesso alla cartella non posso aprire questo emulatore", "Sem acesso à pasta não consigo abrir este emulador",
    ),
    WRONG_FOLDER(
        "That folder doesn't contain this game. Choose the «Roms» folder", "Esa carpeta no contiene este juego. Elige la carpeta «Roms»",
        "Ce dossier ne contient pas ce jeu. Choisissez le dossier « Roms »", "Dieser Ordner enthält das Spiel nicht. Wähle den Ordner «Roms»",
        "Quella cartella non contiene questo gioco. Scegli la cartella «Roms»", "Essa pasta não contém este jogo. Escolhe a pasta «Roms»",
    ),
    PICK_FOLDER(
        "Choose the «Roms» folder and confirm", "Elige la carpeta «Roms» y pulsa «Usar esta carpeta»",
        "Choisissez le dossier « Roms » et validez", "Wähle den Ordner «Roms» und bestätige",
        "Scegli la cartella «Roms» e conferma", "Escolhe a pasta «Roms» e confirma",
    ),
    CANT_OPEN_FROM("I can't open games from {0}", "No sé abrir juegos desde {0}", "Impossible d'ouvrir des jeux depuis {0}", "Spiele aus {0} kann ich nicht öffnen", "Non so aprire giochi da {0}", "Não consigo abrir jogos de {0}"),
    LAUNCH_FAILED(
        "Couldn't open {0}: the emulator is missing or rejects the game", "No se pudo abrir {0}: falta el emulador o no acepta el juego",
        "Impossible d'ouvrir {0} : l'émulateur manque ou refuse le jeu", "{0} ließ sich nicht öffnen: Der Emulator fehlt oder lehnt das Spiel ab",
        "Impossibile aprire {0}: manca l'emulatore o non accetta il gioco", "Não foi possível abrir {0}: falta o emulador ou não aceita o jogo",
    ),
    FILTERS_ELSEWHERE(
        "{0} filters are set in its emulator", "Los filtros de {0} se ajustan en su emulador", "Les filtres de {0} se règlent dans son émulateur",
        "Die Filter für {0} stellst du im Emulator ein", "I filtri di {0} si regolano nel suo emulatore", "Os filtros de {0} ajustam-se no emulador",
    ),
    FRAMING_ELSEWHERE(
        "{0} framing is set in its emulator", "El encuadre de {0} se ajusta en su emulador", "Le cadrage de {0} se règle dans son émulateur",
        "Das Bildformat für {0} stellst du im Emulator ein", "L'inquadratura di {0} si regola nel suo emulatore", "O enquadramento de {0} ajusta-se no emulador",
    ),
    OWN_CONFIG(
        "You already have your own «{0}» configuration in RetroArch; leaving it untouched", "Ya tienes una configuración propia de «{0}» en RetroArch; no la toco",
        "Vous avez déjà votre propre configuration « {0} » dans RetroArch ; je n'y touche pas", "Du hast in RetroArch schon eine eigene Konfiguration für «{0}»; sie bleibt unverändert",
        "Hai già una tua configurazione di «{0}» in RetroArch; non la tocco", "Já tens uma configuração própria de «{0}» no RetroArch; não lhe mexo",
    ),
    ART_FAILED(
        "Couldn't download the images. Check your connection", "No he podido descargar los logos. Revisa la conexión",
        "Impossible de télécharger les images. Vérifiez la connexion", "Die Bilder konnten nicht geladen werden. Prüfe die Verbindung",
        "Impossibile scaricare le immagini. Controlla la connessione", "Não consegui transferir as imagens. Verifica a ligação",
    ),

    NO_MISSING_COVERS("No covers missing in {0}", "No falta ninguna carátula en {0}", "Aucune jaquette manquante pour {0}", "In {0} fehlt kein Cover", "Non manca nessuna copertina in {0}", "Não falta nenhuma capa em {0}"),
    NO_ONLINE_COVERS("No online covers for {0}", "No hay carátulas en línea para {0}", "Pas de jaquettes en ligne pour {0}", "Keine Online-Cover für {0}", "Nessuna copertina online per {0}", "Não há capas online para {0}"),
    SEARCHING_COVERS("Looking for covers… {0} / {1}", "Buscando carátulas… {0} / {1}", "Recherche des jaquettes… {0} / {1}", "Cover werden gesucht… {0} / {1}", "Ricerca copertine… {0} / {1}", "A procurar capas… {0} / {1}"),
    COVERS_RESULT("{0} new covers, {1} not found", "{0} carátulas nuevas, {1} sin encontrar", "{0} nouvelles jaquettes, {1} introuvables", "{0} neue Cover, {1} nicht gefunden", "{0} copertine nuove, {1} non trovate", "{0} capas novas, {1} não encontradas"),
    SS_REJECTED(
        "ScreenScraper rejects the credentials", "ScreenScraper rechaza las credenciales", "ScreenScraper refuse les identifiants",
        "ScreenScraper lehnt die Zugangsdaten ab", "ScreenScraper rifiuta le credenziali", "O ScreenScraper rejeita as credenciais",
    ),
    SS_QUOTA(
        "ScreenScraper has stopped for today (quota or overload)", "ScreenScraper ha cortado por hoy (cupo o saturación)", "ScreenScraper s'arrête pour aujourd'hui (quota ou saturation)",
        "ScreenScraper macht für heute Schluss (Kontingent oder Überlastung)", "ScreenScraper si ferma per oggi (quota o sovraccarico)", "O ScreenScraper parou por hoje (quota ou sobrecarga)",
    ),

    MUSIC("MUSIC", "MÚSICA", "MUSIQUE", "MUSIK", "MUSICA", "MÚSICA"),
    SHUFFLE_ON("Shuffle", "Orden aleatorio", "Lecture aléatoire", "Zufällige Wiedergabe", "Ordine casuale", "Ordem aleatória"),
    SHUFFLE_OFF("List order", "Orden de la lista", "Ordre de la liste", "Reihenfolge der Liste", "Ordine dell'elenco", "Ordem da lista"),
    SEARCHING_MUSIC("Looking for music…", "Buscando música…", "Recherche de musique…", "Musik wird gesucht…", "Ricerca della musica…", "A procurar música…"),
    NO_MUSIC("No music", "No hay música", "Aucune musique", "Keine Musik", "Nessuna musica", "Sem música"),
    NO_MUSIC_HOW(
        "Copy songs to the «Music» folder on the SD card or internal storage and press Y", "Copia canciones a la carpeta «Music» de la SD o de la memoria interna y pulsa Y",
        "Copiez des morceaux dans le dossier « Music » de la carte SD ou de la mémoire interne et appuyez sur Y", "Kopiere Lieder in den Ordner «Music» auf der SD-Karte oder im internen Speicher und drücke Y",
        "Copia dei brani nella cartella «Music» della SD o della memoria interna e premi Y", "Copia músicas para a pasta «Music» do cartão SD ou da memória interna e prime Y",
    ),
    CANT_PLAY("Can't play «{0}»", "No puedo reproducir «{0}»", "Impossible de lire « {0} »", "«{0}» lässt sich nicht abspielen", "Non riesco a riprodurre «{0}»", "Não consigo reproduzir «{0}»");

    val s: String get() = t[I18n.lang.ordinal]

    fun s(vararg args: Any): String = args.foldIndexed(s) { index, text, arg -> text.replace("{$index}", arg.toString()) }
}
