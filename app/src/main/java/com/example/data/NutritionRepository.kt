package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val PREFERENCES_DOC_ID = "preferences"

class NutritionRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(expectedUserId: String): String {
        val currentUid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your nutrition log.")
        check(currentUid == expectedUserId) {
            "Signed-in account changed; please try again."
        }
        return currentUid
    }

    fun observeScansSnapshot(userId: String): Flow<ScansSnapshot> = flow {
        val path = "users/$userId/scans"
        emitAll(
            db.collection("users").document(userId).collection("scans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val status = when {
                        snapshot.metadata.hasPendingWrites() -> SyncStatus.SYNCING
                        snapshot.metadata.isFromCache -> SyncStatus.OFFLINE_CACHE
                        else -> SyncStatus.SYNCED
                    }
                    ScansSnapshot(
                        scans = snapshot.toObjects(
                            FoodScan::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ),
                        syncStatus = status
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeScans(userId: String): Flow<List<FoodScan>> =
        observeScansSnapshot(userId).map { it.scans }

    fun observeProfile(userId: String): Flow<UserProfile> = flow {
        val path = "users/$userId/profile/$PREFERENCES_DOC_ID"
        emitAll(
            db.collection("users").document(userId)
                .collection("profile").document(PREFERENCES_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: defaultProfile(userId)
                    } else {
                        defaultProfile(userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addScan(
        userId: String,
        draft: AiAnalysisDraft,
        mealType: MealType,
        servings: Double,
        dateKey: String = todayDateKey(),
        thumbnailBase64: String = ""
    ): Result<String> {
        var docPath = "users/$userId/scans"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("scans").document()
            docPath = docRef.path

            val safeScore = draft.healthScore.coerceIn(0, 100)
            val safeDateKey = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) {
                dateKey
            } else {
                todayDateKey()
            }

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("foodName", draft.foodName.trim().take(120).ifEmpty { "Scanned Meal" })
                put("scanMode", draft.scanMode.name)
                put("mealType", mealType.name)
                put("servingSize", draft.servingSize.trim().take(80).ifEmpty { "1 serving" })
                put("servings", servings.coerceIn(0.25, 20.0))
                put("calories", draft.calories.coerceIn(0, 10000))
                put("proteinG", draft.proteinG.coerceIn(0.0, 500.0))
                put("carbsG", draft.carbsG.coerceIn(0.0, 1000.0))
                put("fatG", draft.fatG.coerceIn(0.0, 500.0))
                put("fiberG", draft.fiberG.coerceIn(0.0, 200.0))
                put("sugarG", draft.sugarG.coerceIn(0.0, 500.0))
                put("sodiumMg", draft.sodiumMg.coerceIn(0, 20000))
                put("healthScore", safeScore)
                put("healthGrade", HealthGrade.fromScore(safeScore).name)
                put("aiSummary", draft.aiSummary.trim().take(500))
                put("highlights", draft.highlights.sanitizeForRules(8))
                put("warnings", draft.warnings.sanitizeForRules(8))
                put("allergens", draft.allergens.sanitizeForRules(10))
                put("ingredients", draft.ingredients.sanitizeForRules(25))
                put("dateKey", safeDateKey)
                if (thumbnailBase64.isNotBlank() && thumbnailBase64.length <= 60_000) {
                    put("thumbnailBase64", thumbnailBase64)
                }
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateScan(
        userId: String,
        scanId: String,
        foodName: String,
        mealType: MealType,
        servings: Double,
        dateKey: String
    ): Result<Unit> {
        val docPath = "users/$userId/scans/$scanId"
        return try {
            val uid = requireUserId(userId)
            require(scanId.isNotBlank()) { "Scan ID cannot be blank" }
            val safeDateKey = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) {
                dateKey
            } else {
                todayDateKey()
            }
            val docRef = db.collection("users").document(uid).collection("scans").document(scanId)
            docRef.update(
                mapOf(
                    "foodName" to foodName.trim().take(120).ifEmpty { "Scanned Meal" },
                    "mealType" to mealType.name,
                    "servings" to servings.coerceIn(0.25, 20.0),
                    "dateKey" to safeDateKey,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteScan(userId: String, scanId: String): Result<Unit> {
        val docPath = "users/$userId/scans/$scanId"
        return try {
            val uid = requireUserId(userId)
            require(scanId.isNotBlank()) { "Scan ID cannot be blank" }
            db.collection("users").document(uid)
                .collection("scans").document(scanId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveProfile(
        userId: String,
        calorieGoal: Int,
        proteinGoalG: Int,
        carbsGoalG: Int,
        fatGoalG: Int,
        fiberGoalG: Int,
        dietaryTags: List<String>
    ): Result<Unit> {
        val docPath = "users/$userId/profile/$PREFERENCES_DOC_ID"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("profile").document(PREFERENCES_DOC_ID)
            val existingSnap = docRef.get().await()
            val safeTags = dietaryTags.sanitizeForRules(10)
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "calorieGoal" to calorieGoal.coerceIn(800, 10000),
                        "proteinGoalG" to proteinGoalG.coerceIn(10, 500),
                        "carbsGoalG" to carbsGoalG.coerceIn(10, 1000),
                        "fatGoalG" to fatGoalG.coerceIn(10, 400),
                        "fiberGoalG" to fiberGoalG.coerceIn(5, 150),
                        "dietaryTags" to safeTags,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "calorieGoal" to calorieGoal.coerceIn(800, 10000),
                        "proteinGoalG" to proteinGoalG.coerceIn(10, 500),
                        "carbsGoalG" to carbsGoalG.coerceIn(10, 1000),
                        "fatGoalG" to fatGoalG.coerceIn(10, 400),
                        "fiberGoalG" to fiberGoalG.coerceIn(5, 150),
                        "dietaryTags" to safeTags,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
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

    fun observeHydration(userId: String, dateKey: String = todayDateKey()): Flow<DailyHydration> = flow {
        val safeDateKey = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) dateKey else todayDateKey()
        val path = "users/$userId/hydration/$safeDateKey"
        emitAll(
            db.collection("users").document(userId)
                .collection("hydration").document(safeDateKey)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DailyHydration::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: defaultHydration(userId, safeDateKey)
                    } else {
                        defaultHydration(userId, safeDateKey)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun adjustHydration(
        userId: String,
        deltaMl: Int,
        fallbackGoalMl: Int = 2500,
        dateKey: String = todayDateKey()
    ): Result<Int> {
        val safeDateKey = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) dateKey else todayDateKey()
        val docPath = "users/$userId/hydration/$safeDateKey"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("hydration").document(safeDateKey)
            val safeFallbackGoal = fallbackGoalMl.coerceIn(500, 10000)

            val updatedIntake = db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (snapshot.exists()) {
                    val currentIntake = ((snapshot.get("intakeMl") as? Number)?.toInt() ?: 0).coerceIn(0, 20000)
                    val currentGoal = ((snapshot.get("goalMl") as? Number)?.toInt() ?: safeFallbackGoal).coerceIn(500, 10000)
                    val nextIntake = (currentIntake + deltaMl).coerceIn(0, 20000)
                    transaction.update(
                        docRef,
                        mapOf(
                            "intakeMl" to nextIntake,
                            "goalMl" to currentGoal,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    nextIntake
                } else {
                    val nextIntake = deltaMl.coerceIn(0, 20000)
                    transaction.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "dateKey" to safeDateKey,
                            "intakeMl" to nextIntake,
                            "goalMl" to safeFallbackGoal,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    nextIntake
                }
            }.await()
            Result.success(updatedIntake)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveHydrationGoal(
        userId: String,
        goalMl: Int,
        dateKey: String = todayDateKey()
    ): Result<Unit> {
        val safeDateKey = if (Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(dateKey)) dateKey else todayDateKey()
        val docPath = "users/$userId/hydration/$safeDateKey"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("hydration").document(safeDateKey)
            val safeGoal = goalMl.coerceIn(500, 10000)

            db.runTransaction { transaction ->
                val snapshot = transaction.get(docRef)
                if (snapshot.exists()) {
                    val currentIntake = ((snapshot.get("intakeMl") as? Number)?.toInt() ?: 0).coerceIn(0, 20000)
                    transaction.update(
                        docRef,
                        mapOf(
                            "intakeMl" to currentIntake,
                            "goalMl" to safeGoal,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "dateKey" to safeDateKey,
                            "intakeMl" to 0,
                            "goalMl" to safeGoal,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun defaultHydration(userId: String, dateKey: String): DailyHydration = DailyHydration(
        id = dateKey,
        userId = userId,
        dateKey = dateKey,
        intakeMl = 0L,
        goalMl = 2500L
    )

    private fun defaultProfile(userId: String): UserProfile = UserProfile(
        id = PREFERENCES_DOC_ID,
        userId = userId,
        calorieGoal = 2000L,
        proteinGoalG = 120L,
        carbsGoalG = 220L,
        fatGoalG = 65L,
        fiberGoalG = 30L,
        dietaryTags = emptyList()
    )

    private fun List<String>.sanitizeForRules(maxCount: Int): List<String> =
        this.map { it.trim().take(160) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxCount)
}
