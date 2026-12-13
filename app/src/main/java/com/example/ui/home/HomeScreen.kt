package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.signOut
import com.example.data.CalorieRepository
import com.example.data.DateKeyUtils
import com.example.data.MealCategory
import com.example.data.MealEntry
import com.example.ui.calendar.MonthlyCalendarSheet
import com.example.ui.goals.DailyGoalsScreen
import com.example.ui.onboarding.OnboardingQuizScreen
import com.example.ui.reports.WaterReportScreen
import com.example.ui.reports.WeeklySummaryScreen
import com.example.ui.reports.WeightTrackerScreen
import com.example.ui.theme.LocalStatusColors
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

private enum class AppDestination {
    HOME,
    WEEKLY_REPORT,
    WEIGHT_TRACKER,
    WATER_REPORT,
    DAILY_GOALS,
    QUIZ,
}

@Composable
fun HomeScreen(currentUser: FirebaseUser) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val signOutScope = rememberCoroutineScope()
    CalorieHomeRoute(
        userId = currentUser.uid,
        userDisplayName = currentUser.displayName,
        userEmail = currentUser.email,
        onSignOut = {
            signOut(
                credentialManager = credentialManager,
                scope = signOutScope,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalorieHomeRoute(
    userId: String,
    userDisplayName: String?,
    userEmail: String?,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember(context.applicationContext) {
        CalorieRepository(context.applicationContext)
    }
    val viewModel: CalorieViewModel = viewModel(
        key = "calorie_vm_$userId",
        factory = CalorieViewModel.factory(userId, userDisplayName, repository),
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var activeDestination by rememberSaveable { mutableStateOf(AppDestination.HOME) }
    var showCalendarSheet by remember { mutableStateOf(false) }
    var showMealSheet by remember { mutableStateOf(false) }
    var mealSheetDefaultCategory by remember { mutableStateOf<MealCategory?>(null) }
    var editingMeal by remember { mutableStateOf<MealEntry?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                is CalorieEvent.MealAdded ->
                    context.getString(R.string.snackbar_meal_added, event.mealName, event.calories)
                is CalorieEvent.MealUpdated ->
                    context.getString(R.string.snackbar_meal_updated, event.mealName)
                is CalorieEvent.MealDeleted ->
                    context.getString(R.string.snackbar_meal_deleted, event.mealName)
                CalorieEvent.DailyGoalsSaved ->
                    context.getString(R.string.daily_goals_saved)
                is CalorieEvent.WeightLogged ->
                    context.getString(R.string.snackbar_weight_logged, event.weightKg)
                is CalorieEvent.TargetWeightUpdated ->
                    context.getString(R.string.snackbar_target_weight_updated, event.targetWeightKg)
                CalorieEvent.WeightDeleted ->
                    context.getString(R.string.snackbar_weight_deleted)
                is CalorieEvent.ErrorMessage -> event.message
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Wait briefly until initial profile check completes so new users enter the lifestyle quiz smoothly
    if (!uiState.profileLoaded && uiState.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }

    // Automatic initial post-login lifestyle quiz (or manual calculator relaunch)
    if (uiState.needsOnboardingQuiz || activeDestination == AppDestination.QUIZ) {
        val isRetake = !uiState.needsOnboardingQuiz
        OnboardingQuizScreen(
            existingProfile = uiState.userProfile,
            canCancel = isRetake,
            isSaving = uiState.isMutating,
            onCancel = { activeDestination = AppDestination.HOME },
            onFinish = { plan, goalType, activityLevel, dietStyle, currentKg, targetKg, heightCm, age ->
                viewModel.completeOnboardingQuiz(
                    plan = plan,
                    goalType = goalType,
                    activityLevel = activityLevel,
                    dietStyle = dietStyle,
                    currentWeightKg = currentKg,
                    targetWeightKg = targetKg,
                    heightCm = heightCm,
                    age = age,
                    onComplete = { activeDestination = AppDestination.HOME },
                )
            },
        )
        return
    }

    // Full-screen sub-destinations (each has its own BackHandler back to HOME)
    when (activeDestination) {
        AppDestination.WEEKLY_REPORT -> {
            WeeklySummaryScreen(
                uiState = uiState,
                onBack = { activeDestination = AppDestination.HOME },
                onOpenWaterReport = { activeDestination = AppDestination.WATER_REPORT },
                onRequestCoachInsight = { weekOffset -> viewModel.generateWeeklyCoachInsight(weekOffset) },
            )
            return
        }
        AppDestination.WEIGHT_TRACKER -> {
            WeightTrackerScreen(
                uiState = uiState,
                onBack = { activeDestination = AppDestination.HOME },
                onLogWeight = { weightKg, note -> viewModel.logWeightEntry(weightKg, note) },
                onUpdateTargetWeight = { targetKg -> viewModel.updateTargetWeight(targetKg) },
                onDeleteEntry = { entry -> viewModel.deleteWeightEntry(entry) },
            )
            return
        }
        AppDestination.WATER_REPORT -> {
            WaterReportScreen(
                uiState = uiState,
                onBack = { activeDestination = AppDestination.HOME },
                onAdjustWater = { delta, dateKey -> viewModel.adjustWaterCups(delta, dateKey) },
                onEditDailyGoals = { activeDestination = AppDestination.DAILY_GOALS },
            )
            return
        }
        AppDestination.DAILY_GOALS -> {
            DailyGoalsScreen(
                uiState = uiState,
                onBack = { activeDestination = AppDestination.HOME },
                onOpenGoalCalculator = { activeDestination = AppDestination.QUIZ },
                onSaveGoals = { cal, pro, fat, fib, carb, water ->
                    viewModel.updateNutritionGoals(
                        dailyCalorieGoal = cal,
                        proteinGoalG = pro,
                        fatGoalG = fat,
                        fiberGoalG = fib,
                        carbsGoalG = carb,
                        waterGoalCups = water,
                        onSuccess = { activeDestination = AppDestination.HOME },
                    )
                },
            )
            return
        }
        AppDestination.HOME, AppDestination.QUIZ -> Unit
    }

    val statusColors = LocalStatusColors.current
    val drawerHeaderBrush = Brush.linearGradient(
        colors = listOf(statusColors.heroGradStart, statusColors.heroGradEnd)
    )

    // Main Home Dashboard wrapped in Top-Left Navigation Drawer Menu
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.width(300.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(drawerHeaderBrush)
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.nav_drawer_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        text = userDisplayName?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.nav_drawer_subtitle),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White.copy(alpha = 0.95f),
                    )
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_today_diary)) },
                    icon = { Icon(Icons.Rounded.Restaurant, contentDescription = null) },
                    selected = activeDestination == AppDestination.HOME,
                    onClick = {
                        activeDestination = AppDestination.HOME
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag("drawer_home"),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_weekly_report)) },
                    icon = { Icon(Icons.Rounded.Assessment, contentDescription = null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDestination = AppDestination.WEEKLY_REPORT
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag("drawer_weekly_report"),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_weight_tracker)) },
                    icon = { Icon(Icons.Rounded.MonitorWeight, contentDescription = null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDestination = AppDestination.WEIGHT_TRACKER
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag("drawer_weight_tracker"),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_water_report)) },
                    icon = { Icon(Icons.Rounded.WaterDrop, contentDescription = null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDestination = AppDestination.WATER_REPORT
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag("drawer_water_report"),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_monthly_calendar)) },
                    icon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        showCalendarSheet = true
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag("drawer_calendar"),
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_daily_goals)) },
                    icon = { Icon(Icons.Rounded.TrackChanges, contentDescription = null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDestination = AppDestination.DAILY_GOALS
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag("drawer_daily_goals"),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_retake_quiz)) },
                    icon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        activeDestination = AppDestination.QUIZ
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag("drawer_quiz"),
                )

                Spacer(modifier = Modifier.weight(1f))
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                NavigationDrawerItem(
                    label = { Text(stringResource(R.string.nav_sign_out)) },
                    icon = { Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onSignOut()
                    },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .padding(bottom = 12.dp)
                        .testTag("drawer_sign_out"),
                )
            }
        },
    ) {
        val statusColors = LocalStatusColors.current
        val dateTitle = when {
            DateKeyUtils.isToday(uiState.selectedDateKey) -> stringResource(R.string.home_today)
            DateKeyUtils.isYesterday(uiState.selectedDateKey) -> stringResource(R.string.home_yesterday)
            else -> DateKeyUtils.formatShortDate(uiState.selectedDateKey)
        }

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("home_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = stringResource(R.string.nav_menu_desc),
                            )
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { showCalendarSheet = true }
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                .testTag("home_date_dropdown"),
                        ) {
                            Text(
                                text = dateTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.home_open_calendar_desc),
                            )
                        }
                    },
                    actions = {
                        if (!DateKeyUtils.isToday(uiState.selectedDateKey)) {
                            TextButton(
                                onClick = { viewModel.jumpToToday() },
                                modifier = Modifier.testTag("home_jump_today_button"),
                            ) {
                                Text(stringResource(R.string.home_today))
                            }
                        }
                        // Poppy Streak Badge
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier.testTag("home_streak_badge"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = stringResource(R.string.home_streak_desc),
                                    tint = statusColors.popYellow,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = uiState.streakDays.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                        IconButton(
                            onClick = { activeDestination = AppDestination.WEEKLY_REPORT },
                            modifier = Modifier.testTag("home_weekly_icon_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Assessment,
                                contentDescription = stringResource(R.string.home_weekly_report_desc),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
            bottomBar = {
                BottomAiMealBar(
                    aiCountingState = uiState.aiCountingState,
                    onDismissError = { viewModel.clearAiError() },
                    onSubmitMeal = { description, bitmap ->
                        viewModel.estimateAndLogMeal(
                            description = description,
                            preferredCategory = null,
                            mealPhoto = bitmap,
                        )
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (uiState.errorMessage != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.error_load_meals),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { viewModel.retryLoad() }) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 620.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // 7-Day Red/Green Header Calendar Strip
                        item(key = "week_strip") {
                            WeekStripCalendarHeader(
                                days = uiState.weekStripDays,
                                selectedDateKey = uiState.selectedDateKey,
                                onSelectDate = { viewModel.selectDateKey(it) },
                            )
                        }

                        // Calories + Main Nutrients (Protein, Fat, Fiber, Carbs) Hero Card
                        item(key = "hero_card") {
                            CaloriesAndNutrientsCard(
                                uiState = uiState,
                                onEditGoals = { activeDestination = AppDestination.DAILY_GOALS },
                            )
                        }

                        // Water Tracker Quick Card (links to Water Log Report)
                        item(key = "water_card") {
                            WaterTrackerQuickCard(
                                waterCups = uiState.selectedDayWaterCups,
                                waterGoalCups = uiState.waterGoalCups,
                                onDecrement = { viewModel.adjustWaterCups(-1L) },
                                onIncrement = { viewModel.adjustWaterCups(1L) },
                                onOpenWaterReport = { activeDestination = AppDestination.WATER_REPORT },
                            )
                        }

                        // Weekly Review Card (links to Weekly Summary Report)
                        item(key = "weekly_review_card") {
                            WeeklyReviewBannerCard(
                                onViewWeeklyReport = { activeDestination = AppDestination.WEEKLY_REPORT },
                            )
                        }

                        // Grouped Meal Sections (Breakfast, Lunch, Dinner, Snacks)
                        MealCategory.entries.forEach { category ->
                            item(key = "meal_section_${category.name}") {
                                MealCategorySectionCard(
                                    category = category,
                                    meals = uiState.mealsByCategory(category),
                                    dailyGoal = uiState.dailyGoal,
                                    onAddMealToCategory = {
                                        editingMeal = null
                                        mealSheetDefaultCategory = category
                                        viewModel.clearAiError()
                                        showMealSheet = true
                                    },
                                    onEditMeal = { meal ->
                                        editingMeal = meal
                                        mealSheetDefaultCategory = meal.resolvedCategory()
                                        viewModel.clearAiError()
                                        showMealSheet = true
                                    },
                                    onDeleteMeal = { meal -> viewModel.deleteMeal(meal) },
                                )
                            }
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }

    // Monthly Calendar & Weight Progress Sheet
    if (showCalendarSheet) {
        MonthlyCalendarSheet(
            uiState = uiState,
            onSelectDate = { dateKey -> viewModel.selectDateKey(dateKey) },
            onEnsureMonthRange = { dateKey -> viewModel.ensureDateRangeCovers(dateKey) },
            onOpenWeightTracker = { activeDestination = AppDestination.WEIGHT_TRACKER },
            onDismiss = { showCalendarSheet = false },
        )
    }

    // Add / Edit Meal Sheet (Gemini auto-counting with Photo Picker)
    if (showMealSheet) {
        val currentEditing = editingMeal
        AddEditMealSheet(
            editingMeal = currentEditing,
            defaultCategory = mealSheetDefaultCategory,
            aiCountingState = uiState.aiCountingState,
            isSaving = uiState.isMutating,
            onDismiss = {
                showMealSheet = false
                editingMeal = null
                viewModel.clearAiError()
            },
            onDismissAiError = { viewModel.clearAiError() },
            onAutoCountAndSave = { description, preferredCategory, photoBitmap ->
                if (currentEditing == null) {
                    viewModel.estimateAndLogMeal(
                        description = description,
                        preferredCategory = preferredCategory,
                        mealPhoto = photoBitmap,
                        onComplete = {
                            showMealSheet = false
                            editingMeal = null
                        },
                    )
                } else {
                    viewModel.estimateAndUpdateMeal(
                        mealId = currentEditing.id,
                        description = description,
                        preferredCategory = preferredCategory,
                        mealPhoto = photoBitmap,
                        onComplete = {
                            showMealSheet = false
                            editingMeal = null
                        },
                    )
                }
            },
            onSaveWithoutRecount = { name, category ->
                if (currentEditing != null) {
                    viewModel.updateMealWithoutRecount(
                        meal = currentEditing,
                        name = name,
                        category = category,
                        onComplete = {
                            showMealSheet = false
                            editingMeal = null
                        },
                    )
                }
            },
        )
    }
}
