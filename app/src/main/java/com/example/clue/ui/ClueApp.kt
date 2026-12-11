package com.example.clue.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.clue.data.CardDraft
import com.example.clue.data.CardType
import com.example.clue.data.GameSnapshot
import com.example.clue.data.PlayerDraft
import com.example.clue.domain.CandidateStatus
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClueApp(viewModel: ClueViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snapshot = state.snapshot
    val game = snapshot.game
    var screen by rememberSaveable { mutableStateOf("loading") }
    var selectedTab by rememberSaveable { mutableStateOf("board") }
    var selectedPlayer by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedCell by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedTurn by remember { mutableStateOf<Int?>(null) }
    var editingTurn by remember { mutableStateOf<Int?>(null) }
    var showNewGameConfirm by remember { mutableStateOf(false) }
    var confirmedPrompt by remember { mutableStateOf<Pair<String, String>?>(null) }
    var privacyOverlay by rememberSaveable { mutableStateOf(false) }
    var editingVersionId by rememberSaveable { mutableStateOf<String?>(null) }
    var returnScreen by rememberSaveable { mutableStateOf("home") }
    var tutorialReturnScreen by rememberSaveable { mutableStateOf("home") }
    var walkthroughReturnScreen by rememberSaveable { mutableStateOf("tutorial") }
    var tutorialTopicsReturnScreen by rememberSaveable { mutableStateOf("tutorial") }
    var tutorialPageIndex by rememberSaveable { mutableIntStateOf(0) }
    var expandedTutorialTopic by rememberSaveable { mutableStateOf<String?>(null) }
    var showTutorialOffer by rememberSaveable { mutableStateOf(false) }
    var editHandMode by rememberSaveable { mutableStateOf(false) }
    var conflictCheckBaseline by remember { mutableStateOf<Set<String>?>(null) }
    var conflictSelectionCardId by remember { mutableStateOf<String?>(null) }
    var keepConflictHolderId by remember { mutableStateOf<String?>(null) }
    var discardConflictTurns by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val tutorialPreferences = remember(context) { context.getSharedPreferences("clue_companion", Context.MODE_PRIVATE) }
    val snackbarHostState = remember { SnackbarHostState() }
    val currentActionIds = remember(snapshot.actions) { snapshot.actions.map { it.id }.toSet() }
    val conflictCheckReady = conflictCheckBaseline != null && currentActionIds != conflictCheckBaseline
    val duplicateConflict = if (conflictCheckReady) findDuplicateCardConflicts(snapshot).firstOrNull() else null

    LaunchedEffect(conflictCheckReady, duplicateConflict?.cardId) {
        if (conflictCheckReady && duplicateConflict == null) {
            conflictCheckBaseline = null
            conflictSelectionCardId = null
            keepConflictHolderId = null
            discardConflictTurns = emptySet()
        }
    }
    LaunchedEffect(duplicateConflict?.cardId, duplicateConflict?.claims?.map { it.turnNumber to it.holderId }) {
        if (duplicateConflict != null) {
            val holders = duplicateConflict.claims.map { it.holderId }.toSet()
            if (conflictSelectionCardId != duplicateConflict.cardId) {
                conflictSelectionCardId = duplicateConflict.cardId
                keepConflictHolderId = duplicateConflict.claims.first().holderId
                discardConflictTurns = emptySet()
            } else {
                val nextKeeper = keepConflictHolderId?.takeIf { it in holders } ?: duplicateConflict.claims.first().holderId
                keepConflictHolderId = nextKeeper
                discardConflictTurns = discardConflictTurns.filterTo(mutableSetOf()) { turn ->
                    duplicateConflict.claims.any { it.turnNumber == turn && it.holderId != nextKeeper }
                }
            }
        }
    }

    LaunchedEffect(state.error) {
        state.error?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearError()
        }
    }

    LaunchedEffect(snapshot.customizations, state.inference.cells) {
        snapshot.customizations.filter { it.confirmedPromptStatus != null }.forEach { row ->
            val candidate = state.inference.cells[com.example.clue.domain.CellKey(row.playerId, row.cardId)]
            if (candidate?.status == CandidateStatus.POSSIBLE && game != null) {
                viewModel.acknowledgeAppearance(game.id, row.playerId, row.cardId, row.icon, row.backgroundColor, null)
            }
        }
        val prompt = snapshot.customizations.firstNotNullOfOrNull { row ->
            val candidate = state.inference.cells[com.example.clue.domain.CellKey(row.playerId, row.cardId)]
            val status = when (candidate?.status) {
                CandidateStatus.KNOWN -> "has_card"
                CandidateStatus.EXCLUDED -> "not_card"
                else -> null
            }
            if ((row.icon != null || row.backgroundColor != null) && status != null && row.confirmedPromptStatus != status) row.playerId to row.cardId else null
        }
        if (prompt != null) confirmedPrompt = prompt
    }

    LaunchedEffect(game?.id, game?.setupStep, state.busy) {
        if (!state.busy) {
            if (screen == "loading") {
                screen = when {
                    game == null -> "home"
                    game.setupStep == "players" -> "players_setup"
                    game.setupStep == "roster" -> "roster"
                    game.setupStep == "blank" -> "blank"
                    game.setupStep == "version_editor" -> { returnScreen = "roster"; "version_editor" }
                    game.setupStep == "hand" -> "hand"
                    else -> "home"
                }
            }
            if (game == null && screen !in setOf("loading", "version_editor")) screen = "home"
            if (game != null && screen in setOf("players_setup", "roster", "hand") && game.setupStep == "ready") screen = selectedTab
        }
    }

    LaunchedEffect(screen, snapshot.isPlayable) {
        if (screen == "board" && snapshot.isPlayable && !tutorialPreferences.getBoolean("tutorial_offer_shown", false)) {
            tutorialPreferences.edit().putBoolean("tutorial_offer_shown", true).apply()
            showTutorialOffer = true
        }
    }

    fun goTab(tab: String) {
        selectedTab = tab
        selectedPlayer = null
        selectedCell = null
        selectedTurn = null
        screen = tab
    }

    fun back() {
        when (screen) {
            "player_detail" -> { selectedPlayer = null; screen = "players" }
            "tutorial" -> screen = tutorialReturnScreen
            "tutorial_topics" -> screen = tutorialTopicsReturnScreen
            "walkthrough" -> if (tutorialPageIndex > 0) tutorialPageIndex-- else screen = walkthroughReturnScreen
            "versions", "solutions" -> screen = returnScreen
            "version_editor" -> {
                if (game?.setupStep == "version_editor") scope.launch { viewModel.clearDrafts(game.id, "version:"); viewModel.setSetupStep("roster") }
                screen = returnScreen
            }
            "players_setup" -> if (game?.setupStep == "players") screen = "home" else screen = "roster"
            "roster" -> screen = if (game?.variationSource == null) "players_setup" else "home"
            "blank" -> { scope.launch { viewModel.setSetupStep("roster") }; screen = "roster" }
            "hand" -> if (editHandMode) { editHandMode = false; screen = "board" } else screen = "roster"
            else -> screen = if (game != null) "home" else "home"
        }
    }

    fun openTutorial() {
        tutorialReturnScreen = screen
        expandedTutorialTopic = null
        scope.launch { drawerState.close() }
        screen = "tutorial"
    }

    fun startWalkthrough(fromOffer: Boolean) {
        tutorialPageIndex = 0
        walkthroughReturnScreen = if (fromOffer) screen else "tutorial"
        screen = "walkthrough"
    }

    fun browseTutorialTopics(fromScreen: String) {
        tutorialTopicsReturnScreen = fromScreen
        expandedTutorialTopic = null
        screen = "tutorial_topics"
    }

    BackHandler(enabled = screen != "home" || drawerState.isOpen) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            showTutorialOffer -> showTutorialOffer = false
            else -> back()
        }
    }

    val showDrawerButton = screen in setOf("home", "board", "players", "player_detail", "history", "solutions")
    val gameTabsVisible = snapshot.isPlayable && screen in setOf("board", "players", "player_detail", "history")
    val screenTitle = when (screen) {
        "home" -> "Home"
        "players_setup" -> "New Game"
        "roster" -> "Choose a Version"
        "blank" -> "Blank Version"
        "hand" -> "Your Starting Hand"
        "board" -> game?.name ?: "Game Board"
        "players" -> "Players"
        "player_detail" -> snapshot.players.firstOrNull { it.id == selectedPlayer }?.name ?: "Player Details"
        "history" -> "Turn History"
        "versions" -> "Manage Versions"
        "version_editor" -> if (editingVersionId == null) "Add Version" else "Edit Version"
        "solutions" -> "Solution Candidates"
        "tutorial" -> "Tutorial"
        "tutorial_topics" -> "Tutorial topics"
        "walkthrough" -> "Tutorial"
        else -> "Clued In"
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = showDrawerButton,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = Color(0xFFEAF2EC)) {
                Text("Clued In", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(20.dp))
                NavigationDrawerItem(
                    label = { Text("Tutorial") },
                    selected = screen in setOf("tutorial", "tutorial_topics", "walkthrough"),
                    onClick = ::openTutorial
                )
                if (snapshot.game == null) {
                    NavigationDrawerItem(label = { Text("Add Version") }, selected = false, onClick = {
                        scope.launch { drawerState.close() }
                        returnScreen = "home"; editingVersionId = null; screen = "version_editor"
                    })
                } else if (snapshot.isPlayable) {
                    NavigationDrawerItem(label = { Text("Manage Versions") }, selected = false, onClick = {
                        scope.launch { drawerState.close() }
                        returnScreen = screen; screen = "versions"
                    })
                    if (screen != "home") NavigationDrawerItem(label = { Text("Solution Candidates") }, selected = false, onClick = {
                        scope.launch { drawerState.close() }
                        returnScreen = screen; screen = "solutions"
                    })
                    if (screen == "board") NavigationDrawerItem(label = { Text("Edit Starting Hand") }, selected = false, onClick = {
                        scope.launch { drawerState.close() }
                        editHandMode = true; screen = "hand"
                    })
                    if (screen == "board" && snapshot.customizations.any { it.icon != null || it.backgroundColor != null }) {
                        NavigationDrawerItem(label = { Text("Revert all to auto") }, selected = false, onClick = {
                            scope.launch { drawerState.close(); viewModel.revertAllAppearance(game!!.id) }
                        })
                    }
                }
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Clued In", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(screenTitle, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    },
                    navigationIcon = {
                        if (screen in setOf("tutorial", "tutorial_topics", "walkthrough")) {
                            IconButton(onClick = ::back) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        } else if (screen == "player_detail" || screen == "solutions") {
                            IconButton(onClick = ::back) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (screen == "solutions") "Back to game" else "Back to players"
                                )
                            }
                        } else if (showDrawerButton) {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Open menu")
                            }
                        } else if (screen in setOf("versions", "version_editor", "blank", "hand")) {
                            IconButton(onClick = ::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                        }
                    },
                    actions = {
                        if (screen == "board") {
                            IconButton(onClick = { privacyOverlay = true }) {
                                Icon(Icons.Default.Visibility, contentDescription = "Hide game board", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (gameTabsVisible) NavigationBar(
                    containerColor = Color(0xFFEAF2EC),
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    listOf("board" to "Game Board", "players" to "Players", "history" to "History").forEach { (route, label) ->
                        NavigationBarItem(
                            selected = selectedTab == route,
                            onClick = { goTab(route) },
                            icon = { Text(if (route == "board") "▦" else if (route == "players") "♟" else "◷") },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ForestGreen,
                                selectedTextColor = ForestGreen,
                                indicatorColor = Color(0xFFC8DDCC),
                                unselectedIconColor = Color(0xFF627568),
                                unselectedTextColor = Color(0xFF627568)
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (screen) {
                    "loading" -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    "home" -> HomeScreen(
                        snapshot = snapshot,
                        onStart = { scope.launch { if (viewModel.startNewGame()) screen = "players_setup" } },
                        onResume = {
                            when (game?.setupStep) {
                                "players" -> screen = "players_setup"
                                "roster" -> screen = "roster"
                                "hand" -> screen = "hand"
                                else -> goTab("board")
                            }
                        },
                        onNewGame = { showNewGameConfirm = true }
                    )
                    "players_setup" -> NewGameSetupScreen(snapshot, viewModel,
                        onContinue = { screen = "roster" })
                    "roster" -> RosterSelectionScreen(snapshot, onDefault = {
                        scope.launch { if (viewModel.chooseDefault(game!!.id)) screen = "hand" }
                    }, onVersion = { id -> scope.launch { if (viewModel.chooseVersion(game!!.id, id)) screen = "hand" } },
                        onBlank = { scope.launch { if (viewModel.setSetupStep("blank")) screen = "blank" } }, onAddVersion = { scope.launch { if (viewModel.setSetupStep("version_editor")) { returnScreen = "roster"; editingVersionId = null; screen = "version_editor" } } })
                    "blank" -> BlankRosterScreen(game?.id.orEmpty(), snapshot, viewModel, onContinue = { cards ->
                        scope.launch { if (viewModel.chooseBlank(game!!.id, cards)) screen = "hand" }
                    })
                    "hand" -> InitialHandScreen(snapshot, viewModel, editHandMode, onDone = {
                        editHandMode = false
                        if (snapshot.isPlayable) screen = "board" else goTab("board")
                    })
                    "board" -> GameBoardScreen(snapshot, state.inference, onCell = { playerId, cardId -> selectedCell = playerId to cardId }, onLogTurn = { selectedTurn = -1 }, onSolution = { returnScreen = "board"; screen = "solutions" })
                    "players" -> PlayerListScreen(snapshot, state.inference, onPlayer = { selectedPlayer = it; screen = "player_detail" })
                    "player_detail" -> selectedPlayer?.let { PlayerDetailScreen(snapshot, state.inference, it, onTurn = { selectedTurn = it }) }
                    "history" -> HistoryScreen(snapshot, onTurn = { selectedTurn = it })
                    "tutorial" -> TutorialLandingScreen(
                        onStart = { startWalkthrough(fromOffer = false) },
                        onBrowseTopics = { browseTutorialTopics("tutorial") }
                    )
                    "tutorial_topics" -> TutorialTopicsScreen(
                        expandedTopicId = expandedTutorialTopic,
                        onToggleTopic = { topicId -> expandedTutorialTopic = if (expandedTutorialTopic == topicId) null else topicId }
                    )
                    "walkthrough" -> TutorialWalkthroughScreen(
                        pageIndex = tutorialPageIndex,
                        onBack = { back() },
                        onNext = { tutorialPageIndex = (tutorialPageIndex + 1).coerceAtMost(tutorialPages.lastIndex) },
                        onSkip = { screen = walkthroughReturnScreen },
                        onDone = { screen = walkthroughReturnScreen },
                        onReadTopic = { topicId ->
                            expandedTutorialTopic = topicId
                            browseTutorialTopics("walkthrough")
                        }
                    )
                    "versions" -> VersionManagerScreen(snapshot, onAdd = { editingVersionId = null; returnScreen = "versions"; screen = "version_editor" }, onEdit = { id ->
                        editingVersionId = id
                        returnScreen = "versions"
                        screen = "version_editor"
                    }, onDelete = { id -> scope.launch { viewModel.deleteVersion(id) } })
                    "version_editor" -> VersionEditorScreen(viewModel, editingVersionId, game?.id?.takeIf { game.setupStep == "version_editor" }, snapshot, onSave = { name, cards ->
                        scope.launch {
                            if (viewModel.saveVersion(name, cards, editingVersionId)) {
                                if (game?.setupStep == "version_editor") { viewModel.clearDrafts(game.id, "version:"); viewModel.setSetupStep("roster") }
                                screen = returnScreen; editingVersionId = null
                            }
                        }
                    })
                    "solutions" -> SolutionScreen(snapshot, state.inference, onTurn = { selectedTurn = it })
                }
            }
        }
    }

    if (showTutorialOffer) AlertDialog(
        onDismissRequest = { showTutorialOffer = false },
        containerColor = Color(0xFFEAF2EC),
        title = { Text("Welcome to Clued In") },
        text = { Text("Would you like a quick tour of the game board, turn logging, and deductions?") },
        confirmButton = {
            TextButton(onClick = {
                showTutorialOffer = false
                startWalkthrough(fromOffer = true)
            }) { Text("Take a quick tour") }
        },
        dismissButton = { TextButton(onClick = { showTutorialOffer = false }) { Text("Not now") } }
    )

    if (showNewGameConfirm) AlertDialog(
        onDismissRequest = { showNewGameConfirm = false },
        title = { Text("Create a new game?") },
        text = { Text("This deletes the saved game and its notes, turns, hand, and board customizations. Saved versions remain.") },
        confirmButton = { TextButton(onClick = {
            showNewGameConfirm = false
            scope.launch { if (viewModel.replaceGame()) screen = "players_setup" }
        }) { Text("Delete and Continue") } },
        dismissButton = { TextButton(onClick = { showNewGameConfirm = false }) { Text("Cancel") } }
    )

    confirmedPrompt?.let { (playerId, cardId) ->
        val row = snapshot.customizations.firstOrNull { it.playerId == playerId && it.cardId == cardId }
        val candidate = state.inference.cells[com.example.clue.domain.CellKey(playerId, cardId)]
        val status = if (candidate?.status == CandidateStatus.KNOWN) "has_card" else "not_card"
        AlertDialog(
            onDismissRequest = { confirmedPrompt = null },
            title = { Text("Confirmed cell") },
            text = {
                Text(
                    if (row?.icon != null) "Inference now confirms this player ${if (status == "has_card") "has" else "does not have"} this card. Reset the box to the inferred icon on white?"
                    else "Inference now confirms this player ${if (status == "has_card") "has" else "does not have"} this card. Your background color will be kept."
                )
            },
            confirmButton = { TextButton(onClick = {
                confirmedPrompt = null
                scope.launch {
                    if (row?.icon != null) viewModel.clearAppearance(game!!.id, playerId, cardId)
                    else viewModel.acknowledgeAppearance(game!!.id, playerId, cardId, row?.icon, row?.backgroundColor, status)
                }
            }) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (row?.icon != null) {
                        Text("Reset to")
                        Icon(
                            imageVector = if (status == "has_card") Icons.Default.Check else Icons.Default.Close,
                            contentDescription = if (status == "has_card") "checkmark" else "X"
                        )
                    } else Text("Keep my color")
                }
            } },
            dismissButton = if (row?.icon != null) ({
                TextButton(onClick = {
                    confirmedPrompt = null
                    scope.launch { viewModel.acknowledgeAppearance(game!!.id, playerId, cardId, row.icon, row.backgroundColor, status) }
                }) { Text("Keep my style") }
            }) else null
        )
    }

    selectedCell?.let { (playerId, cardId) ->
        CellDetailDialog(snapshot, state.inference, playerId, cardId, viewModel, onDismiss = { selectedCell = null }, onTurn = { turn -> selectedCell = null; selectedTurn = turn })
    }
    selectedTurn?.let { turn ->
        if (turn == -1) TurnEntrySheet(snapshot, viewModel, onDismiss = { selectedTurn = null }, onTurnSaved = { before -> conflictCheckBaseline = before })
        else TurnDetailDialog(snapshot, turn, onDismiss = { selectedTurn = null }, onEdit = { editingTurn = turn; selectedTurn = null })
    }
    editingTurn?.let { turn -> TurnEntrySheet(snapshot, viewModel, turnNumber = turn, onDismiss = { editingTurn = null }, onTurnSaved = { before -> conflictCheckBaseline = before }) }
    duplicateConflict?.let { conflict ->
        val cardName = snapshot.cards.firstOrNull { it.cardId == conflict.cardId }?.displayName ?: "this card"
        val keeperId = keepConflictHolderId ?: conflict.claims.first().holderId
        AlertDialog(
            onDismissRequest = {
                conflictCheckBaseline = null
                conflictSelectionCardId = null
                keepConflictHolderId = null
                discardConflictTurns = emptySet()
            },
            title = { Text("Conflicting card records") },
            text = {
                Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("$cardName is recorded as being held by more than one player. Choose which player’s claim to keep, then select any conflicting turns to discard or edit.")
                    conflict.claims.groupBy { it.holderId }.forEach { (holderId, claims) ->
                        val holderName = snapshot.players.firstOrNull { it.id == holderId }?.name ?: "Unknown player"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = keeperId == holderId, onClick = {
                                keepConflictHolderId = holderId
                                discardConflictTurns = discardConflictTurns - claims.map { it.turnNumber }.toSet()
                            })
                            Column {
                                Text("Keep $holderName as the holder", fontWeight = FontWeight.SemiBold)
                                Text("Recorded on turn${if (claims.size == 1) "" else "s"} ${claims.map { it.turnNumber }.distinct().sorted().joinToString()}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        claims.forEach { claim ->
                            val guesserName = snapshot.players.firstOrNull { it.id == claim.guesserId }?.name ?: "the guesser"
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (holderId != keeperId) {
                                    Checkbox(
                                        checked = claim.turnNumber in discardConflictTurns,
                                        onCheckedChange = { checked ->
                                            discardConflictTurns = if (checked) discardConflictTurns + claim.turnNumber else discardConflictTurns - claim.turnNumber
                                        }
                                    )
                                } else Spacer(Modifier.width(48.dp))
                                Text("Turn ${claim.turnNumber}: $holderName showed $cardName to $guesserName", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = {
                                    conflictCheckBaseline = null
                                    conflictSelectionCardId = null
                                    keepConflictHolderId = null
                                    discardConflictTurns = emptySet()
                                    editingTurn = claim.turnNumber
                                    selectedTurn = null
                                }) { Text("Edit") }
                            }
                        }
                    }
                    Text("Discarding a turn also removes its other recorded actions and notes.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = discardConflictTurns.isNotEmpty() && game != null,
                    onClick = {
                        val turnsToDiscard = discardConflictTurns.filterTo(mutableSetOf()) { turn ->
                            conflict.claims.any { it.turnNumber == turn && it.holderId != keeperId }
                        }
                        scope.launch {
                            if (turnsToDiscard.isNotEmpty() && viewModel.deleteTurns(game!!.id, turnsToDiscard)) {
                                discardConflictTurns = emptySet()
                            }
                        }
                    }
                ) { Text("Discard selected turns") }
            },
            dismissButton = {
                TextButton(onClick = {
                    conflictCheckBaseline = null
                    conflictSelectionCardId = null
                    keepConflictHolderId = null
                    discardConflictTurns = emptySet()
                }) { Text("Review later") }
            }
        )
    }
    if (privacyOverlay && screen == "board") Dialog(onDismissRequest = { }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Box(Modifier.fillMaxSize().clickable { privacyOverlay = false }) {
                Text("Tap anywhere to reveal", Modifier.align(Alignment.Center), color = Color.White, style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = { privacyOverlay = false }, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                    Icon(Icons.Default.Visibility, contentDescription = "Reveal game board", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(snapshot: GameSnapshot, onStart: () -> Unit, onResume: () -> Unit, onNewGame: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Track the clues. Solve the case.", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (snapshot.game == null) {
            Text("Start a game to record your hand, turns, and deductions.")
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) { Text("Start Game") }
        } else {
            Text(snapshot.game.name, style = MaterialTheme.typography.titleLarge)
            if (snapshot.isPending) {
                Text("Your setup is saved and ready to continue.")
                Button(onClick = onResume, modifier = Modifier.fillMaxWidth()) { Text("Resume Setup") }
            } else {
                Button(onClick = onResume, modifier = Modifier.fillMaxWidth()) { Text(if (snapshot.isCompleted) "Review Game" else "Resume Game") }
                OutlinedButton(onClick = onNewGame, modifier = Modifier.fillMaxWidth()) { Text("Create New Game") }
            }
        }
    }
}

@Composable
private fun NewGameSetupScreen(snapshot: GameSnapshot, vm: ClueViewModel, onContinue: () -> Unit) {
    val game = snapshot.game ?: return
    var name by remember(game.id) { mutableStateOf(game.name) }
    var players by remember(game.id) {
        mutableStateOf(snapshot.players.sortedBy { it.seatOrder }.map { PlayerDraft(it.id, it.name, it.characterName, it.isLocal) })
    }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun persist() { scope.launch { vm.savePlayerDraft(game.id, name, players) } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Game details", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(name, { name = it; persist() }, label = { Text("Game name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Players", style = MaterialTheme.typography.titleMedium)
        Text("Player order matters for turn logging. Arrange players in the order they take turns.", style = MaterialTheme.typography.bodySmall)
        players.forEachIndexed { index, player ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (index == 0) "You (first seat)" else "Player ${index + 1}", fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(player.name, { value -> players = players.toMutableList().also { it[index] = player.copy(name = value) }; persist() }, label = { Text("Player name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(player.character.orEmpty(), { value -> players = players.toMutableList().also { it[index] = player.copy(character = value) }; persist() }, label = { Text("Character token (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    if (!player.isLocal) Row {
                        if (index > 1) TextButton(onClick = { players = players.toMutableList().also { val p = it.removeAt(index); it.add(index - 1, p) }; persist() }) { Text("Move up") }
                        if (index < players.lastIndex) TextButton(onClick = { players = players.toMutableList().also { val p = it.removeAt(index); it.add(index + 1, p) }; persist() }) { Text("Move down") }
                        TextButton(onClick = { players = players.toMutableList().also { it.removeAt(index) }; persist() }) { Text("Remove") }
                    }
                }
            }
        }
        if (players.size < 6) OutlinedButton(onClick = { players = players + PlayerDraft(); persist() }, modifier = Modifier.fillMaxWidth()) { Text("Add Player") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            val normalized = players.map { it.name.trim().lowercase(Locale.ROOT) }
            error = when {
                name.isBlank() -> "Enter a game name."
                players.size < 2 -> "Add at least one other player."
                players.any { it.name.isBlank() } -> "Enter a name for every player."
                normalized.toSet().size != normalized.size -> "Player names must be unique."
                else -> null
            }
            if (error == null) scope.launch { if (vm.saveGameAndPlayers(game.id, name, players)) onContinue() }
        }, modifier = Modifier.fillMaxWidth()) { Text("Start Game") }
        Text("Setup is saved automatically so you can resume if the app closes.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun RosterSelectionScreen(snapshot: GameSnapshot, onDefault: () -> Unit, onVersion: (String) -> Unit, onBlank: () -> Unit, onAddVersion: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Choose the cards for this game. The selected roster is copied into this game.")
        Button(onClick = onDefault, modifier = Modifier.fillMaxWidth()) { Text("Default") }
        snapshot.versions.forEach { version -> OutlinedButton(onClick = { onVersion(version.id) }, modifier = Modifier.fillMaxWidth()) { Text(version.name) } }
        OutlinedButton(onClick = onBlank, modifier = Modifier.fillMaxWidth()) { Text("Blank roster") }
        TextButton(onClick = onAddVersion, modifier = Modifier.fillMaxWidth()) { Text("+ Add Clue Variation") }
    }
}

@Composable
private fun BlankRosterScreen(gameId: String, snapshot: GameSnapshot, vm: ClueViewModel, onContinue: (List<CardDraft>) -> Unit) {
    val scope = rememberCoroutineScope()
    fun readDrafts(): Map<CardType, List<CardDraft>> {
        val rows = snapshot.setupDrafts.filter { it.key.startsWith("blank:") }.associate { it.key.removePrefix("blank:") to it.value }
        val ids = rows.keys.mapNotNull { it.substringBefore(':').takeIf(String::isNotBlank) }.distinct()
        return CardType.entries.associateWith { type -> ids.mapNotNull { id ->
            if (rows["$id:type"] == type.key) CardDraft(id, type, rows["$id:name"].orEmpty()) else null
        } }
    }
    var cards by remember(gameId) { mutableStateOf(readDrafts()) }
    var duplicate by remember { mutableStateOf<String?>(null) }
    fun persist(next: Map<CardType, List<CardDraft>>) {
        cards = next
        val values = next.values.flatten().flatMap { card -> listOf("${card.id}:type" to card.type.key, "${card.id}:name" to card.name) }.toMap()
        scope.launch { vm.saveDrafts(gameId, "blank:", values) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Build a roster for this game only. Add at least one card in every category.")
        CardType.entries.forEach { type ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(type.label, style = MaterialTheme.typography.titleMedium)
                cards[type].orEmpty().forEachIndexed { index, card ->
                    OutlinedTextField(card.name, { value -> persist(cards.toMutableMap().also { it[type] = it[type].orEmpty().toMutableList().also { list -> list[index] = card.copy(name = value) } }) }, label = { Text("Card name") }, modifier = Modifier.fillMaxWidth(), trailingIcon = { TextButton(onClick = { persist(cards.toMutableMap().also { it[type] = it[type].orEmpty().filterIndexed { i, _ -> i != index } }) }) { Text("Remove") } })
                }
                OutlinedButton(onClick = { persist(cards.toMutableMap().also { it[type] = it[type].orEmpty() + CardDraft(type = type, name = "") }) }) { Text("Add ${type.label.removeSuffix("s").removeSuffix("es")}") }
            }
        }
        duplicate?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            val all = cards.values.flatten()
            val repeats = all.groupBy { it.type to it.name.trim().lowercase(Locale.ROOT) }.any { (key, rows) -> key.second.isBlank() || rows.size > 1 }
            duplicate = if (repeats) "Card names must be nonblank and unique within each category." else null
            if (!repeats && CardType.entries.all { type -> cards[type].orEmpty().isNotEmpty() }) onContinue(all) else if (!repeats) duplicate = "Add at least one card in every category."
        }, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
    }
}

@Composable
private fun VersionEditorScreen(vm: ClueViewModel, existingId: String?, draftGameId: String?, snapshot: GameSnapshot, onSave: (String, List<CardDraft>) -> Unit) {
    fun restoreDrafts(): Pair<String, Map<CardType, List<CardDraft>>> {
        val rows = snapshot.setupDrafts.filter { it.key.startsWith("version:") }.associate { it.key.removePrefix("version:") to it.value }
        val ids = rows.keys.mapNotNull { it.substringBefore(':').takeIf { id -> id !in setOf("name", "") } }.distinct()
        val cardRows = CardType.entries.associateWith { type -> ids.mapNotNull { id ->
            if (rows["$id:type"] == type.key) CardDraft(id, type, rows["$id:name"].orEmpty()) else null
        } }
        return rows["name"].orEmpty() to cardRows
    }
    val initialDraft = remember(existingId, draftGameId) { restoreDrafts() }
    var name by remember(existingId, draftGameId) { mutableStateOf(if (existingId == null) initialDraft.first else "") }
    var cards by remember(existingId, draftGameId) { mutableStateOf(if (existingId == null) initialDraft.second else CardType.entries.associateWith { emptyList<CardDraft>() }) }
    var error by remember(existingId) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun persistDraft(nextName: String = name, nextCards: Map<CardType, List<CardDraft>> = cards) {
        if (draftGameId != null) {
            val values = nextCards.values.flatten().flatMap { card -> listOf("${card.id}:type" to card.type.key, "${card.id}:name" to card.name) }.toMap().toMutableMap()
            values["name"] = nextName
            scope.launch { vm.saveDrafts(draftGameId, "version:", values) }
        }
    }
    fun updateCards(next: Map<CardType, List<CardDraft>>) { cards = next; persistDraft(nextCards = next) }
    LaunchedEffect(existingId) {
        if (existingId != null) {
            val saved = vm.state.value.snapshot.versions.firstOrNull { it.id == existingId }
            name = saved?.name.orEmpty()
            cards = CardType.entries.associateWith { type -> vm.versionCards(existingId).filter { it.type == type } }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OutlinedTextField(name, { name = it; persistDraft(nextName = it) }, label = { Text("Version name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        CardType.entries.forEach { type ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(type.label, style = MaterialTheme.typography.titleMedium)
                cards[type].orEmpty().forEachIndexed { index, card ->
                    OutlinedTextField(card.name, { value -> updateCards(cards.toMutableMap().also { it[type] = it[type].orEmpty().toMutableList().also { list -> list[index] = card.copy(name = value) } }) }, label = { Text("Card name") }, modifier = Modifier.fillMaxWidth(), trailingIcon = { TextButton(onClick = { updateCards(cards.toMutableMap().also { it[type] = it[type].orEmpty().filterIndexed { i, _ -> i != index } }) }) { Text("Remove") } })
                }
                OutlinedButton(onClick = { updateCards(cards.toMutableMap().also { it[type] = it[type].orEmpty() + CardDraft(type = type, name = "") }) }) { Text("Add card") }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            val all = cards.values.flatten()
            val duplicate = all.any { it.name.isBlank() } || all.groupBy { it.type to it.name.trim().lowercase(Locale.ROOT) }.any { it.value.size > 1 }
            error = when {
                name.isBlank() -> "Enter a version name."
                duplicate -> "Card names must be nonblank and unique within each category."
                CardType.entries.any { cards[it].orEmpty().isEmpty() } -> "Add at least one card in every category."
                else -> null
            }
            if (error == null) onSave(name, all)
        }, modifier = Modifier.fillMaxWidth()) { Text("Save Version") }
    }
}

@Composable
private fun VersionManagerScreen(snapshot: GameSnapshot, onAdd: () -> Unit, onEdit: (String) -> Unit, onDelete: (String) -> Unit) {
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Default", style = MaterialTheme.typography.titleMedium)
        Text("The standard Clue roster is built in and cannot be edited or deleted.")
        snapshot.versions.forEach { version ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(version.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { onEdit(version.id) }) { Text("Edit") }
                    TextButton(onClick = { confirmDelete = version.id }) { Text("Delete") }
                }
            }
        }
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("Add Version") }
    }
    confirmDelete?.let { id ->
        val name = snapshot.versions.firstOrNull { it.id == id }?.name.orEmpty()
        AlertDialog(onDismissRequest = { confirmDelete = null }, title = { Text("Delete version?") }, text = { Text("Delete $name? The active game's copied cards will stay the same.") }, confirmButton = { TextButton(onClick = { confirmDelete = null; onDelete(id) }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } })
    }
}

private data class ShownCardClaim(val cardId: String, val turnNumber: Int, val holderId: String, val guesserId: String)
private data class DuplicateCardConflict(val cardId: String, val claims: List<ShownCardClaim>)

private fun findDuplicateCardConflicts(snapshot: GameSnapshot): List<DuplicateCardConflict> {
    val actionsById = snapshot.actions.associateBy { it.id }
    return snapshot.asks.mapNotNull { ask ->
        if (ask.response != "shown") return@mapNotNull null
        val cardId = ask.shownCardId ?: return@mapNotNull null
        val action = actionsById[ask.guessId] ?: return@mapNotNull null
        ShownCardClaim(cardId, action.turnNumber, ask.askedPlayerId, action.guesserId)
    }.groupBy { it.cardId }
        .mapNotNull { (cardId, claims) ->
            val uniqueClaims = claims.distinctBy { it.turnNumber to it.holderId }.sortedBy { it.turnNumber }
            if (uniqueClaims.map { it.holderId }.distinct().size > 1) DuplicateCardConflict(cardId, uniqueClaims) else null
        }
        .sortedBy { conflict -> conflict.claims.first().turnNumber }
}
