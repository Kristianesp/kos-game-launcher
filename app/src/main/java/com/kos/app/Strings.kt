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
    THEME("Theme", "Tema", "Thème", "Design", "Tema", "Tema"),
    THEME_DARK("Dark", "Oscuro", "Sombre", "Dunkel", "Scuro", "Escuro"),
    THEME_LIGHT("Light", "Claro", "Clair", "Hell", "Chiaro", "Claro"),
    THEME_OLED("OLED (pure black)", "OLED (negro puro)", "OLED (noir pur)", "OLED (reines Schwarz)", "OLED (nero puro)", "OLED (preto puro)"),
    CARD_BACK("Card background", "Fondo de las tarjetas", "Fond des cartes", "Kartenhintergrund", "Sfondo delle schede", "Fundo dos cartões"),
    CARD_BACK_ON("Shown", "Con fondo", "Avec fond", "Mit Hintergrund", "Con sfondo", "Com fundo"),
    CARD_BACK_OFF("Hidden", "Sin fondo", "Sans fond", "Ohne Hintergrund", "Senza sfondo", "Sem fundo"),
    REFLECTION("Floor reflection", "Reflejo en el suelo", "Reflet au sol", "Bodenspiegelung", "Riflesso sul pavimento", "Reflexo no chão"),
    REFLECTION_ON("On", "Activado", "Activé", "An", "Attivo", "Ligado"),
    REFLECTION_OFF("Off", "Desactivado", "Désactivé", "Aus", "Disattivo", "Desligado"),
    BUTTON_LEGEND("Button legend", "Leyenda de botones", "Légende des boutons", "Tastenlegende", "Legenda dei tasti", "Legenda dos botões"),
    MEDIA_CROP("Fill the cartridge label", "Llenar la etiqueta del cartucho", "Remplir l'étiquette de la cartouche", "Moduletikett ausfüllen", "Riempi l'etichetta della cartuccia", "Preencher a etiqueta do cartucho"),
    MEDIA_CROP_ON("Yes, cropping the cover", "Sí, recortando la carátula", "Oui, en rognant la jaquette", "Ja, Cover zuschneiden", "Sì, ritagliando la copertina", "Sim, recortando a capa"),
    MEDIA_CROP_OFF("No, whole cover", "No, carátula entera", "Non, jaquette entière", "Nein, ganzes Cover", "No, copertina intera", "Não, capa inteira"),
    MEDIA_TURN("Cartridge position", "Posición del cartucho", "Position de la cartouche", "Lage des Moduls", "Posizione della cartuccia", "Posição do cartucho"),
    MEDIA_TURN_UP("Upright", "De pie", "Debout", "Hochkant", "In piedi", "De pé"),
    MEDIA_TURN_FLAT("Original (lying)", "Original (tumbado)", "Originale (couchée)", "Original (liegend)", "Originale (sdraiata)", "Original (deitado)"),
    DUAL("Second screen", "Segunda pantalla", "Second écran", "Zweiter Bildschirm", "Secondo schermo", "Segundo ecrã"),
    DUAL_OFF("Not used", "Sin usar", "Inutilisé", "Nicht benutzt", "Non usato", "Sem uso"),
    DUAL_STAGE("Showcase (R3 swaps)", "Escaparate (R3 intercambia)", "Vitrine (R3 échange)", "Vitrine (R3 tauscht)", "Vetrina (R3 scambia)", "Montra (R3 troca)"),
    DUAL_LIST("Game list (R3 swaps)", "Lista de juegos (R3 intercambia)", "Liste des jeux (R3 échange)", "Spieleliste (R3 tauscht)", "Elenco giochi (R3 scambia)", "Lista de jogos (R3 troca)"),
    GAME_SCREEN("Screen for the game", "Pantalla del juego", "Écran du jeu", "Bildschirm für das Spiel", "Schermo del gioco", "Ecrã do jogo"),
    HOLD("hold", "mantén", "maintenir", "halten", "tieni", "manter"),
    TAB_LOOK("Look", "Aspecto", "Apparence", "Aussehen", "Aspetto", "Aspeto"),
    TAB_PLAY("Play", "Juego", "Jeu", "Spiel", "Gioco", "Jogo"),
    TAB_APP("K'Os", "K'Os", "K'Os", "K'Os", "K'Os", "K'Os"),
    SECTION("Section", "Sección", "Section", "Bereich", "Sezione", "Secção"),
    HELP_FILTER(
        "Screen effect drawn over the game: scanlines, LCD grid…", "Efecto de pantalla sobre el juego: líneas de tubo, rejilla LCD…",
        "Effet d'écran sur le jeu : lignes de tube, grille LCD…", "Bildschirmeffekt über dem Spiel: Scanlines, LCD-Raster…",
        "Effetto schermo sul gioco: scanline, griglia LCD…", "Efeito de ecrã sobre o jogo: linhas de tubo, grelha LCD…",
    ),
    HELP_FRAMING(
        "How the picture fits the screen: original shape, exact pixels or stretched.", "Cómo encaja la imagen en la pantalla: su forma original, píxeles exactos o estirada.",
        "Comment l'image tient à l'écran : forme d'origine, pixels exacts ou étirée.", "Wie das Bild auf den Bildschirm passt: Originalform, exakte Pixel oder gestreckt.",
        "Come l'immagine si adatta allo schermo: forma originale, pixel esatti o allungata.", "Como a imagem cabe no ecrã: forma original, píxeis exatos ou esticada.",
    ),
    HELP_CARDS(
        "What each system card shows in the main list.", "Qué enseña la tarjeta de cada sistema en la lista principal.",
        "Ce que montre la carte de chaque système dans la liste principale.", "Was die Karte jedes Systems in der Hauptliste zeigt.",
        "Cosa mostra la scheda di ogni sistema nella lista principale.", "O que mostra o cartão de cada sistema na lista principal.",
    ),
    HELP_COVERS(
        "Games as flat covers, covers in 3D or their cartridge or disc.", "Los juegos como carátula plana, carátulas en 3D o su cartucho o disco.",
        "Les jeux en jaquette plate, jaquettes en 3D ou leur cartouche ou disque.", "Spiele als flaches Cover, Cover in 3D oder als Modul bzw. Disc.",
        "I giochi come copertina piatta, copertine in 3D o la loro cartuccia o disco.", "Os jogos como capa plana, capas em 3D ou o seu cartucho ou disco.",
    ),
    HELP_THEME(
        "Colours of the whole launcher: dark, light or pure black for OLED screens.", "Colores de todo el lanzador: oscuro, claro o negro puro para pantallas OLED.",
        "Couleurs de tout le lanceur : sombre, clair ou noir pur pour les écrans OLED.", "Farben des ganzen Launchers: dunkel, hell oder reines Schwarz für OLED-Bildschirme.",
        "Colori di tutto il launcher: scuro, chiaro o nero puro per schermi OLED.", "Cores de todo o launcher: escuro, claro ou preto puro para ecrãs OLED.",
    ),
    HELP_CARD_BACK(
        "The box behind each system on controller and console cards. Without it only the drawing shows; logo cards keep it.", "El recuadro tras cada sistema en las tarjetas de mandos y consolas. Sin él queda solo el dibujo; las de logos lo conservan.",
        "Le cadre derrière chaque système sur les cartes manettes et consoles. Sans lui, seul le dessin reste ; les logos le gardent.", "Der Kasten hinter jedem System bei Controller- und Konsolenkarten. Ohne bleibt nur die Zeichnung; Logokarten behalten ihn.",
        "Il riquadro dietro ogni sistema nelle schede di controller e console. Senza resta solo il disegno; i loghi lo mantengono.", "A caixa atrás de cada sistema nos cartões de comandos e consolas. Sem ela fica só o desenho; os logótipos mantêm-na.",
    ),
    HELP_REFLECTION(
        "The mirror image on the floor under covers and boxes in 3D. Hiding it draws less.", "La imagen reflejada en el suelo bajo las carátulas y cajas en 3D. Sin él se dibuja menos.",
        "L'image reflétée au sol sous les jaquettes et boîtes en 3D. Sans lui, moins à dessiner.", "Das Spiegelbild am Boden unter Covern und Hüllen in 3D. Ohne wird weniger gezeichnet.",
        "L'immagine riflessa sul pavimento sotto copertine e scatole in 3D. Senza si disegna meno.", "A imagem refletida no chão sob as capas e caixas em 3D. Sem ele desenha-se menos.",
    ),
    HELP_BEZELS(
        "Colour of the frame around the game. Pure black saves battery on OLED.", "Color del marco alrededor del juego. El negro puro ahorra batería en OLED.",
        "Couleur du cadre autour du jeu. Le noir pur économise la batterie sur OLED.", "Farbe des Rahmens um das Spiel. Reines Schwarz spart Akku bei OLED.",
        "Colore della cornice attorno al gioco. Il nero puro risparmia batteria su OLED.", "Cor da moldura em volta do jogo. O preto puro poupa bateria em OLED.",
    ),
    HELP_LANGUAGE(
        "Language of K'Os. Automatic follows the console.", "Idioma de K'Os. Automático sigue al de la consola.",
        "Langue de K'Os. Automatique suit celle de la console.", "Sprache von K'Os. Automatisch folgt der Konsole.",
        "Lingua di K'Os. Automatica segue quella della console.", "Idioma do K'Os. Automático segue o da consola.",
    ),
    HELP_ORDER(
        "Order of the games inside every system.", "Orden de los juegos dentro de cada sistema.",
        "Ordre des jeux dans chaque système.", "Reihenfolge der Spiele in jedem System.",
        "Ordine dei giochi in ogni sistema.", "Ordem dos jogos dentro de cada sistema.",
    ),
    HELP_LEGEND(
        "The row at the bottom that says what each button does.", "La fila de abajo que dice qué hace cada botón.",
        "La ligne du bas qui indique ce que fait chaque bouton.", "Die Zeile unten, die zeigt, was jede Taste tut.",
        "La riga in basso che dice cosa fa ogni tasto.", "A linha de baixo que diz o que faz cada botão.",
    ),
    HELP_EMULATOR(
        "App or core that runs the games of this system.", "App o núcleo que abre los juegos de este sistema.",
        "Appli ou cœur qui lance les jeux de ce système.", "App oder Core, die die Spiele dieses Systems startet.",
        "App o core che avvia i giochi di questo sistema.", "App ou núcleo que abre os jogos deste sistema.",
    ),
    HELP_UPDATE(
        "Looks for a newer K'Os and installs it.", "Busca una versión nueva de K'Os y la instala.",
        "Cherche une version plus récente de K'Os et l'installe.", "Sucht eine neuere K'Os-Version und installiert sie.",
        "Cerca una versione più recente di K'Os e la installa.", "Procura uma versão mais recente do K'Os e instala-a.",
    ),
    HELP_IN_GAME(
        "Menu over the running game to save, load, restart or quit.", "Menú sobre el juego en marcha para guardar, cargar, reiniciar o salir.",
        "Menu par-dessus le jeu pour sauvegarder, charger, relancer ou quitter.", "Menü über dem laufenden Spiel: speichern, laden, neu starten oder beenden.",
        "Menu sopra il gioco per salvare, caricare, riavviare o uscire.", "Menu sobre o jogo para guardar, carregar, reiniciar ou sair.",
    ),
    HELP_CROP(
        "Fill the whole label with the cover, even if its edges are cut.", "Llena toda la etiqueta con la carátula, aunque se recorten sus bordes.",
        "Remplit toute l'étiquette avec la jaquette, quitte à rogner ses bords.", "Füllt das ganze Etikett mit dem Cover, auch wenn Ränder abgeschnitten werden.",
        "Riempie tutta l'etichetta con la copertina, anche tagliandone i bordi.", "Preenche toda a etiqueta com a capa, mesmo cortando as margens.",
    ),
    HELP_TURN(
        "Stand the cartridge upright so its cover looks bigger.", "Pon el cartucho de pie para que su carátula se vea más grande.",
        "Met la cartouche debout pour que sa jaquette paraisse plus grande.", "Stellt das Modul hochkant, damit das Cover größer wirkt.",
        "Mette la cartuccia in piedi così la copertina si vede più grande.", "Põe o cartucho de pé para a capa parecer maior.",
    ),
    HELP_DUAL(
        "What the other screen shows. While you play it dims and goes dark.", "Qué enseña la otra pantalla. Mientras juegas se atenúa y se apaga.",
        "Ce que montre l'autre écran. Pendant le jeu, il s'atténue puis s'éteint.", "Was der andere Bildschirm zeigt. Beim Spielen dimmt er und wird dunkel.",
        "Cosa mostra l'altro schermo. Mentre giochi si attenua e si spegne.", "O que mostra o outro ecrã. Enquanto jogas escurece e apaga-se.",
    ),
    HELP_GAME_SCREEN(
        "Screen where this system's games open. Holding A uses the other one.", "Pantalla donde se abren los juegos de este sistema. Mantener A usa la otra.",
        "Écran où s'ouvrent les jeux de ce système. Maintenir A utilise l'autre.", "Bildschirm, auf dem die Spiele dieses Systems starten. A halten nimmt den anderen.",
        "Schermo dove si aprono i giochi di questo sistema. Tenere A usa l'altro.", "Ecrã onde abrem os jogos deste sistema. Manter A usa o outro.",
    ),
    VIDEOS("Game videos", "Vídeos de los juegos", "Vidéos des jeux", "Spielvideos", "Video dei giochi", "Vídeos dos jogos"),
    VIDEOS_NOW("At once", "Al momento", "Aussitôt", "Sofort", "Subito", "De imediato"),
    VIDEOS_AFTER("After {0} s", "A los {0} s", "Après {0} s", "Nach {0} s", "Dopo {0} s", "Após {0} s"),
    VIDEOS_OFF("Off", "Apagados", "Désactivées", "Aus", "Spenti", "Desligados"),
    HELP_VIDEOS(
        "After the chosen wait, the video of the selected game plays where its cover is. X shows it full screen.",
        "Tras la espera elegida, el vídeo del juego elegido se reproduce donde está su carátula. X lo pone a pantalla completa.",
        "Après l'attente choisie, la vidéo du jeu choisi passe à la place de sa jaquette. X l'affiche en plein écran.",
        "Nach der gewählten Wartezeit läuft das Video des gewählten Spiels an der Stelle des Covers. X zeigt es im Vollbild.",
        "Dopo l'attesa scelta, il video del gioco scelto parte al posto della copertina. X lo mostra a schermo intero.",
        "Após a espera escolhida, o vídeo do jogo escolhido passa no lugar da capa. X mostra-o em ecrã inteiro.",
    ),
    FETCH_COVERS("Missing covers", "Carátulas que faltan", "Jaquettes manquantes", "Fehlende Cover", "Copertine mancanti", "Capas em falta"),
    FETCH_COVERS_GO("Download for {0}", "Descargar las de {0}", "Télécharger pour {0}", "Für {0} herunterladen", "Scarica per {0}", "Transferir as de {0}"),
    HELP_FETCH(
        "Looks online for the covers the selected system is missing.", "Busca en línea las carátulas que le faltan al sistema elegido.",
        "Cherche en ligne les jaquettes qui manquent au système choisi.", "Sucht online die Cover, die dem gewählten System fehlen.",
        "Cerca online le copertine che mancano al sistema scelto.", "Procura online as capas que faltam ao sistema escolhido.",
    ),
    NO_MEDIA("This game has no video or cover", "Este juego no tiene vídeo ni carátula", "Ce jeu n'a ni vidéo ni jaquette", "Dieses Spiel hat weder Video noch Cover", "Questo gioco non ha video né copertina", "Este jogo não tem vídeo nem capa"),
    SHOWN("Shown", "Visible", "Visible", "Sichtbar", "Visibile", "Visível"),
    HIDDEN("Hidden", "Oculta", "Masquée", "Ausgeblendet", "Nascosta", "Oculta"),
    AUTOMATIC("Automatic", "Automático", "Automatique", "Automatisch", "Automatica", "Automático"),

    TAB_CART("Cartridge", "Cartucho", "Cartouche", "Modul", "Cartuccia", "Cartucho"),
    SHELL_COLOR("Shell colour", "Color de la carcasa", "Couleur de la coque", "Gehäusefarbe", "Colore del guscio", "Cor da carcaça"),
    SHELL_FINISH("Finish", "Acabado", "Finition", "Oberfläche", "Finitura", "Acabamento"),
    SHELL_PICK("Own image", "Imagen propia", "Image personnelle", "Eigenes Bild", "Immagine propria", "Imagem própria"),
    SHELL_PICK_GO("Choose a file…", "Elegir un archivo…", "Choisir un fichier…", "Datei wählen…", "Scegli un file…", "Escolher um ficheiro…"),
    LABEL_FAILED("That image could not be copied", "No se ha podido copiar esa imagen", "Impossible de copier cette image", "Das Bild konnte nicht kopiert werden", "Impossibile copiare l'immagine", "Não foi possível copiar essa imagem"),
    IMAGE_OWN("Own label", "Etiqueta propia", "Étiquette personnelle", "Eigenes Etikett", "Etichetta propria", "Etiqueta própria"),
    HELP_SHELL_PICK(
        "Pick any image on the console: it is copied to the labels folder of the system and kept for this game.", "Elige cualquier imagen de la consola: se copia a la carpeta labels del sistema y queda guardada para este juego.",
        "Choisissez une image de la console : elle est copiée dans le dossier labels du système et gardée pour ce jeu.", "Beliebiges Bild der Konsole wählen: Es wird in den Ordner labels des Systems kopiert und für dieses Spiel behalten.",
        "Scegli un'immagine della console: viene copiata nella cartella labels del sistema e conservata per questo gioco.", "Escolha qualquer imagem da consola: é copiada para a pasta labels do sistema e fica guardada para este jogo.",
    ),
    SHELL_LABEL("Label", "Etiqueta", "Étiquette", "Etikett", "Etichetta", "Etiqueta"),
    SHELL_RESET("Reset", "Restablecer", "Réinitialiser", "Zurücksetzen", "Ripristina", "Repor"),
    SHELL_RESET_GO("Back to automatic", "Volver a automático", "Revenir en automatique", "Zurück auf automatisch", "Torna ad automatico", "Voltar ao automático"),
    HELP_SHELL_COLOR(
        "Colour of this game's cartridge. Automatic uses the one it came out with.", "Color del cartucho de este juego. Automático usa el que tuvo al salir.",
        "Couleur de la cartouche de ce jeu. Automatique reprend celle d'origine.", "Farbe des Moduls dieses Spiels. Automatisch nimmt die originale.",
        "Colore della cartuccia di questo gioco. Automatico usa quello originale.", "Cor do cartucho deste jogo. Automático usa a original.",
    ),
    HELP_SHELL_FINISH(
        "Plastic of this game's cartridge: plain, glitter, translucent or both.", "Plástico del cartucho de este juego: liso, con purpurina, translúcido o las dos cosas.",
        "Plastique de la cartouche de ce jeu : lisse, pailleté, translucide ou les deux.", "Kunststoff des Moduls dieses Spiels: glatt, Glitzer, durchscheinend oder beides.",
        "Plastica della cartuccia di questo gioco: liscia, glitter, traslucida o entrambe.", "Plástico do cartucho deste jogo: liso, com purpurina, translúcido ou ambos.",
    ),
    HELP_SHELL_LABEL(
        "Picture on the cartridge label: the cover or another image of the game.", "Imagen de la etiqueta del cartucho: la carátula u otra imagen del juego.",
        "Image de l'étiquette de la cartouche : la jaquette ou une autre image du jeu.", "Bild auf dem Etikett des Moduls: das Cover oder ein anderes Bild des Spiels.",
        "Immagine dell'etichetta della cartuccia: la copertina o un'altra immagine del gioco.", "Imagem da etiqueta do cartucho: a capa ou outra imagem do jogo.",
    ),
    HELP_SHELL_RESET(
        "Forget this game's colour, finish and label.", "Olvida el color, el acabado y la etiqueta de este juego.",
        "Oublie la couleur, la finition et l'étiquette de ce jeu.", "Vergisst Farbe, Oberfläche und Etikett dieses Spiels.",
        "Dimentica colore, finitura ed etichetta di questo gioco.", "Esquece a cor, o acabamento e a etiqueta deste jogo.",
    ),

    COLOR_LIGHT_GRAY("Light grey", "Gris claro", "Gris clair", "Hellgrau", "Grigio chiaro", "Cinzento claro"),
    COLOR_GRAY("Grey", "Gris", "Gris", "Grau", "Grigio", "Cinzento"),
    COLOR_DARK_GRAY("Dark grey", "Gris oscuro", "Gris foncé", "Dunkelgrau", "Grigio scuro", "Cinzento escuro"),
    COLOR_BLACK("Black", "Negro", "Noir", "Schwarz", "Nero", "Preto"),
    COLOR_WHITE("White", "Blanco", "Blanc", "Weiß", "Bianco", "Branco"),
    COLOR_RED("Red", "Rojo", "Rouge", "Rot", "Rosso", "Vermelho"),
    COLOR_BLUE("Blue", "Azul", "Bleu", "Blau", "Blu", "Azul"),
    COLOR_YELLOW("Yellow", "Amarillo", "Jaune", "Gelb", "Giallo", "Amarelo"),
    COLOR_GREEN("Green", "Verde", "Vert", "Grün", "Verde", "Verde"),
    COLOR_ORANGE("Orange", "Naranja", "Orange", "Orange", "Arancione", "Laranja"),
    COLOR_PURPLE("Purple", "Morado", "Violet", "Lila", "Viola", "Roxo"),
    COLOR_PINK("Pink", "Rosa", "Rose", "Rosa", "Rosa", "Cor-de-rosa"),
    COLOR_TURQUOISE("Turquoise", "Turquesa", "Turquoise", "Türkis", "Turchese", "Turquesa"),
    COLOR_GOLD("Gold", "Oro", "Or", "Gold", "Oro", "Dourado"),
    COLOR_SILVER("Silver", "Plata", "Argent", "Silber", "Argento", "Prateado"),
    COLOR_CLEAR("Clear", "Transparente", "Transparent", "Transparent", "Trasparente", "Transparente"),

    FINISH_PLAIN("Plain", "Liso", "Lisse", "Glatt", "Liscio", "Liso"),
    FINISH_GLITTER("Glitter", "Purpurina", "Paillettes", "Glitzer", "Glitter", "Purpurina"),
    FINISH_CLEAR("Translucent", "Translúcido", "Translucide", "Durchscheinend", "Traslucido", "Translúcido"),
    FINISH_CLEAR_GLITTER(
        "Translucent with glitter", "Translúcido con purpurina", "Translucide pailleté", "Durchscheinend mit Glitzer", "Traslucido con glitter", "Translúcido com purpurina",
    ),

    IMAGE_COVER("Cover", "Carátula", "Jaquette", "Cover", "Copertina", "Capa"),
    IMAGE_MIX("Mix image", "Imagen mixta", "Image mixte", "Mischbild", "Immagine mista", "Imagem mista"),
    IMAGE_SCREENSHOT("Screenshot", "Captura", "Capture d'écran", "Screenshot", "Schermata", "Captura de ecrã"),
    IMAGE_TITLE("Title screen", "Pantalla de título", "Écran titre", "Titelbild", "Schermata del titolo", "Ecrã de título"),
    IMAGE_MARQUEE("Marquee", "Marquesina", "Marquee", "Marquee", "Marquee", "Marquise"),
    IMAGE_BOX3D("3D box", "Caja 3D", "Boîte 3D", "3D-Box", "Scatola 3D", "Caixa 3D"),
    IMAGE_FANART("Fan art", "Fan art", "Fan art", "Fan-Art", "Fan art", "Fan art"),
    IMAGE_BACK("Back cover", "Contraportada", "Dos de la jaquette", "Rückseite", "Retro della copertina", "Contracapa"),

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
        "A  Play     B  Back     X  Media     Y  View     SELECT  Favourite     START  Settings",
        "A  Jugar     B  Atrás     X  Media     Y  Vista     SELECT  Favorito     START  Ajustes",
        "A  Jouer     B  Retour     X  Média     Y  Vue     SELECT  Favori     START  Réglages",
        "A  Spielen     B  Zurück     X  Medien     Y  Ansicht     SELECT  Favorit     START  Einstellungen",
        "A  Gioca     B  Indietro     X  Media     Y  Vista     SELECT  Preferito     START  Impostazioni",
        "A  Jogar     B  Voltar     X  Média     Y  Vista     SELECT  Favorito     START  Definições",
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
    IN_GAME_ASK(
        "The in-game menu (SELECT + START to save, load, restart or quit) needs K'Os turned on in Android's accessibility settings. It only watches those two buttons and never reads the screen.",
        "El menú en el juego (SELECT + START para guardar, cargar, reiniciar o salir) necesita que actives K'Os en los ajustes de accesibilidad de Android. Solo mira esos dos botones y nunca lee la pantalla.",
        "Le menu en jeu (SELECT + START pour sauvegarder, charger, redémarrer ou quitter) nécessite d'activer K'Os dans les réglages d'accessibilité d'Android. Il ne regarde que ces deux boutons et ne lit jamais l'écran.",
        "Das Menü im Spiel (SELECT + START zum Speichern, Laden, Neustarten oder Beenden) braucht K'Os in den Android-Bedienungshilfen aktiviert. Es beachtet nur diese zwei Tasten und liest nie den Bildschirm.",
        "Il menu nel gioco (SELECT + START per salvare, caricare, riavviare o uscire) richiede di attivare K'Os nelle impostazioni di accessibilità di Android. Guarda solo quei due tasti e non legge mai lo schermo.",
        "O menu no jogo (SELECT + START para guardar, carregar, reiniciar ou sair) precisa de K'Os ativado nas definições de acessibilidade do Android. Só olha para esses dois botões e nunca lê o ecrã.",
    ),
    IN_GAME_ASK_OFF(
        "Android has turned the in-game menu off (it does so when the app is force-closed). Turn K'Os back on in the accessibility settings to use SELECT + START in games.",
        "Android ha desactivado el menú en el juego (lo hace al forzar el cierre de la app). Vuelve a activar K'Os en los ajustes de accesibilidad para usar SELECT + START en los juegos.",
        "Android a désactivé le menu en jeu (il le fait quand l'app est fermée de force). Réactivez K'Os dans les réglages d'accessibilité pour utiliser SELECT + START en jeu.",
        "Android hat das Menü im Spiel deaktiviert (das passiert beim erzwungenen Beenden der App). Aktiviere K'Os erneut in den Bedienungshilfen, um SELECT + START in Spielen zu nutzen.",
        "Android ha disattivato il menu nel gioco (lo fa quando l'app viene chiusa forzatamente). Riattiva K'Os nelle impostazioni di accessibilità per usare SELECT + START nei giochi.",
        "O Android desativou o menu no jogo (fá-lo ao forçar o fecho da app). Volta a ativar K'Os nas definições de acessibilidade para usar SELECT + START nos jogos.",
    ),
    IN_GAME_ASK_HINTS("A  Turn on     B  Not now", "A  Activar     B  Ahora no", "A  Activer     B  Plus tard", "A  Aktivieren     B  Nicht jetzt", "A  Attiva     B  Non ora", "A  Ativar     B  Agora não"),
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
