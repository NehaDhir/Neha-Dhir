package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CalorieRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid"
        emitAll(
            db.collection("users")
                .document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMealsInRange(
        userId: String,
        startDateKey: String,
        endDateKey: String,
    ): Flow<List<MealEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        require(DateKeyUtils.isValidDateKey(startDateKey) && DateKeyUtils.isValidDateKey(endDateKey)) {
            "Invalid date range: $startDateKey..$endDateKey"
        }
        val path = "users/$uid/meals"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("meals")
                .whereGreaterThanOrEqualTo("dateKey", startDateKey)
                .whereLessThanOrEqualTo("dateKey", endDateKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MealEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDailyLogsInRange(
        userId: String,
        startDateKey: String,
        endDateKey: String,
    ): Flow<List<DailyLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        require(DateKeyUtils.isValidDateKey(startDateKey) && DateKeyUtils.isValidDateKey(endDateKey)) {
            "Invalid date range: $startDateKey..$endDateKey"
        }
        val path = "users/$uid/dailyLogs"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("dailyLogs")
                .whereGreaterThanOrEqualTo("dateKey", startDateKey)
                .whereLessThanOrEqualTo("dateKey", endDateKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveOnboardingProfile(
        userId: String,
        plan: CalculatedNutritionPlan,
        goalType: GoalType,
        activityLevel: ActivityLevel,
        dietStyle: DietStyle,
        currentWeightKg: Double,
        targetWeightKg: Double,
        heightCm: Long,
        age: Long,
        displayName: String?,
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            validatePlanBounds(plan)
            val safeWeight = currentWeightKg.coerceIn(25.0, 350.0)
            val safeTargetWeight = targetWeightKg.coerceIn(25.0, 350.0)
            val safeHeight = heightCm.coerceIn(100L, 250L)
            val safeAge = age.coerceIn(13L, 110L)

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()

            val sanitizedName = displayName?.trim()?.take(80)?.ifBlank { null }
            if (existingSnap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "dailyCalorieGoal" to plan.dailyCalorieGoal,
                    "proteinGoalG" to plan.proteinGoalG,
                    "fatGoalG" to plan.fatGoalG,
                    "fiberGoalG" to plan.fiberGoalG,
                    "carbsGoalG" to plan.carbsGoalG,
                    "waterGoalCups" to plan.waterGoalCups,
                    "goalType" to goalType.name,
                    "activityLevel" to activityLevel.name,
                    "dietStyle" to dietStyle.name,
                    "currentWeightKg" to safeWeight,
                    "targetWeightKg" to safeTargetWeight,
                    "heightCm" to safeHeight,
                    "age" to safeAge,
                    "quizDone" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (sanitizedName != null) updates["displayName"] = sanitizedName
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "dailyCalorieGoal" to plan.dailyCalorieGoal,
                    "proteinGoalG" to plan.proteinGoalG,
                    "fatGoalG" to plan.fatGoalG,
                    "fiberGoalG" to plan.fiberGoalG,
                    "carbsGoalG" to plan.carbsGoalG,
                    "waterGoalCups" to plan.waterGoalCups,
                    "goalType" to goalType.name,
                    "activityLevel" to activityLevel.name,
                    "dietStyle" to dietStyle.name,
                    "currentWeightKg" to safeWeight,
                    "targetWeightKg" to safeTargetWeight,
                    "heightCm" to safeHeight,
                    "age" to safeAge,
                    "quizDone" to true,
                    "displayName" to sanitizedName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNutritionGoals(
        userId: String,
        dailyCalorieGoal: Long,
        proteinGoalG: Long,
        fatGoalG: Long,
        fiberGoalG: Long,
        carbsGoalG: Long,
        waterGoalCups: Long,
        displayName: String? = null,
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            validatePlanBounds(
                CalculatedNutritionPlan(
                    dailyCalorieGoal = dailyCalorieGoal,
                    proteinGoalG = proteinGoalG,
                    fatGoalG = fatGoalG,
                    fiberGoalG = fiberGoalG,
                    carbsGoalG = carbsGoalG,
                    waterGoalCups = waterGoalCups,
                )
            )
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()

            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "dailyCalorieGoal" to dailyCalorieGoal,
                        "proteinGoalG" to proteinGoalG,
                        "fatGoalG" to fatGoalG,
                        "fiberGoalG" to fiberGoalG,
                        "carbsGoalG" to carbsGoalG,
                        "waterGoalCups" to waterGoalCups,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val sanitizedName = displayName?.trim()?.take(80)?.ifBlank { null }
                val payload = mapOf(
                    "userId" to uid,
                    "dailyCalorieGoal" to dailyCalorieGoal,
                    "proteinGoalG" to proteinGoalG,
                    "fatGoalG" to fatGoalG,
                    "fiberGoalG" to fiberGoalG,
                    "carbsGoalG" to carbsGoalG,
                    "waterGoalCups" to waterGoalCups,
                    "quizDone" to true,
                    "displayName" to sanitizedName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCurrentWeight(userId: String, weightKg: Double): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(weightKg in 25.0..350.0) { "Weight must be between 25 and 350 kg" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "currentWeightKg" to weightKg,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dailyCalorieGoal" to DEFAULT_DAILY_GOAL,
                        "currentWeightKg" to weightKg,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addMeal(
        userId: String,
        name: String,
        calories: Long,
        proteinG: Long,
        fatG: Long,
        fiberG: Long,
        carbsG: Long,
        portion: String?,
        category: MealCategory,
        dateKey: String,
        note: String? = null,
    ): Result<Unit> {
        var docPath = "users/$userId/meals"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }

            val trimmedName = name.trim().take(MAX_MEAL_NAME_LENGTH)
            require(trimmedName.isNotEmpty()) { "Meal name must not be blank" }
            require(calories in MIN_MEAL_CALORIES..MAX_MEAL_CALORIES) {
                "Calories out of bounds"
            }
            require(DateKeyUtils.isValidDateKey(dateKey)) { "Invalid date key: $dateKey" }
            val trimmedPortion = portion?.trim()?.take(MAX_MEAL_PORTION_LENGTH)?.ifBlank { null }
            val trimmedNote = note?.trim()?.take(MAX_MEAL_NOTE_LENGTH)?.ifBlank { null }

            val docRef = db.collection("users").document(uid).collection("meals").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to trimmedName,
                "calories" to calories,
                "proteinG" to proteinG.coerceIn(0L, 500L),
                "fatG" to fatG.coerceIn(0L, 500L),
                "fiberG" to fiberG.coerceIn(0L, 200L),
                "carbsG" to carbsG.coerceIn(0L, 1000L),
                "portion" to trimmedPortion,
                "category" to category.name,
                "dateKey" to dateKey,
                "note" to trimmedNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMeal(
        userId: String,
        mealId: String,
        name: String,
        calories: Long,
        proteinG: Long,
        fatG: Long,
        fiberG: Long,
        carbsG: Long,
        portion: String?,
        category: MealCategory,
        note: String? = null,
    ): Result<Unit> {
        var docPath = "users/$userId/meals/$mealId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(mealId.isNotBlank()) { "Meal ID must not be blank" }

            val trimmedName = name.trim().take(MAX_MEAL_NAME_LENGTH)
            require(trimmedName.isNotEmpty()) { "Meal name must not be blank" }
            require(calories in MIN_MEAL_CALORIES..MAX_MEAL_CALORIES) { "Calories out of bounds" }
            val trimmedPortion = portion?.trim()?.take(MAX_MEAL_PORTION_LENGTH)?.ifBlank { null }
            val trimmedNote = note?.trim()?.take(MAX_MEAL_NOTE_LENGTH)?.ifBlank { null }

            val docRef = db.collection("users").document(uid).collection("meals").document(mealId)
            docPath = docRef.path
            val updates = mutableMapOf<String, Any>(
                "name" to trimmedName,
                "calories" to calories,
                "proteinG" to proteinG.coerceIn(0L, 500L),
                "fatG" to fatG.coerceIn(0L, 500L),
                "fiberG" to fiberG.coerceIn(0L, 200L),
                "carbsG" to carbsG.coerceIn(0L, 1000L),
                "category" to category.name,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            updates["portion"] = trimmedPortion ?: FieldValue.delete()
            updates["note"] = trimmedNote ?: FieldValue.delete()
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMeal(userId: String, mealId: String): Result<Unit> {
        var docPath = "users/$userId/meals/$mealId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(mealId.isNotBlank()) { "Meal ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("meals").document(mealId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setWaterCups(userId: String, dateKey: String, cups: Long): Result<Unit> {
        var docPath = "users/$userId/dailyLogs/$dateKey"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(DateKeyUtils.isValidDateKey(dateKey)) { "Invalid date key: $dateKey" }
            val safeCups = cups.coerceIn(0L, 30L)
            val docRef = db.collection("users").document(uid).collection("dailyLogs").document(dateKey)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "waterCups" to safeCups,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "waterCups" to safeCups,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeWeightEntries(userId: String): Flow<List<WeightEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid/weightLogs"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("weightLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WeightEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<WeightEntry> { it.dateKey }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addWeightEntry(
        userId: String,
        weightKg: Double,
        dateKey: String = DateKeyUtils.todayKey(),
        note: String? = null,
    ): Result<Unit> {
        var docPath = "users/$userId/weightLogs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(weightKg in 25.0..350.0) { "Weight must be between 25 and 350 kg" }
            require(DateKeyUtils.isValidDateKey(dateKey)) { "Invalid date key: $dateKey" }
            val trimmedNote = note?.trim()?.take(140)?.ifBlank { null }

            val entryRef = db.collection("users").document(uid).collection("weightLogs").document()
            docPath = entryRef.path
            val payload = mapOf(
                "userId" to uid,
                "weightKg" to weightKg,
                "dateKey" to dateKey,
                "note" to trimmedNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            entryRef.set(payload).await()

            // Keep profile currentWeightKg synced with latest logged weight
            updateCurrentWeight(uid, weightKg)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWeightEntry(userId: String, entryId: String): Result<Unit> {
        var docPath = "users/$userId/weightLogs/$entryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(entryId.isNotBlank()) { "Weight entry ID must not be blank" }
            val entryRef = db.collection("users").document(uid).collection("weightLogs").document(entryId)
            docPath = entryRef.path
            entryRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTargetWeight(userId: String, targetWeightKg: Double): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(targetWeightKg in 25.0..350.0) { "Target weight must be between 25 and 350 kg" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "targetWeightKg" to targetWeightKg,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dailyCalorieGoal" to DEFAULT_DAILY_GOAL,
                        "targetWeightKg" to targetWeightKg,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun validatePlanBounds(plan: CalculatedNutritionPlan) {
        require(plan.dailyCalorieGoal in MIN_DAILY_GOAL..MAX_DAILY_GOAL) { "Calorie goal out of bounds" }
        require(plan.proteinGoalG in MIN_PROTEIN_GOAL_G..MAX_PROTEIN_GOAL_G) { "Protein goal out of bounds" }
        require(plan.fatGoalG in MIN_FAT_GOAL_G..MAX_FAT_GOAL_G) { "Fat goal out of bounds" }
        require(plan.fiberGoalG in MIN_FIBER_GOAL_G..MAX_FIBER_GOAL_G) { "Fiber goal out of bounds" }
        require(plan.carbsGoalG in MIN_CARBS_GOAL_G..MAX_CARBS_GOAL_G) { "Carbs goal out of bounds" }
        require(plan.waterGoalCups in MIN_WATER_GOAL_CUPS..MAX_WATER_GOAL_CUPS) { "Water goal out of bounds" }
    }
}
