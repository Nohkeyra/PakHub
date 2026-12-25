package com.example.data.repository

import com.example.domain.model.CustomerNotice
import com.example.domain.model.SavedLocation
import com.example.domain.model.CompanyPresetRecord
import com.example.domain.model.UserProfileRecord
import com.example.domain.billing.FinanceOffice
import com.google.firebase.Firebase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

interface ClientDirectoryRepository {
    fun observeCompanyPresets(uid: String, isAdmin: Boolean): Flow<PresetStreamResult>
    fun observeUserProfile(uid: String): Flow<ProfileStreamResult>
}

sealed interface PresetStreamResult {
    data class Success(val presets: List<CompanyPresetRecord>) : PresetStreamResult
    data class Failure(val permissionDenied: Boolean, val detail: String) : PresetStreamResult
}

sealed interface ProfileStreamResult {
    data class Success(val profile: UserProfileRecord?) : ProfileStreamResult
    data class Failure(val permissionDenied: Boolean, val detail: String) : ProfileStreamResult
}

/**
 * Strictly read-only Firestore `(default)` listener for `company_presets` and own `users/{uid}`.
 * Matches `firestore.rules` (`allow write: if false` on `company_presets`).
 */
class FirestoreClientDirectoryRepository(
    private val firestoreProvider: () -> FirebaseFirestore = { Firebase.firestore },
) : ClientDirectoryRepository {

    override fun observeCompanyPresets(uid: String, isAdmin: Boolean): Flow<PresetStreamResult> = callbackFlow {
        val firestore = firestoreProvider()
        val query = if (isAdmin) {
            firestore.collection("company_presets").limit(300)
        } else {
            firestore.collection("company_presets").whereEqualTo("userId", uid)
        }

        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(
                    PresetStreamResult.Failure(
                        permissionDenied = error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED,
                        detail = error.message ?: error.code.name,
                    ),
                )
                return@addSnapshotListener
            }

            val items = snapshot?.documents
                .orEmpty()
                .mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    CompanyPresetRecord(
                        id = doc.id,
                        userId = (data["userId"] as? String)?.trim().orEmpty(),
                        presetName = (data["presetName"] as? String)?.trim().orEmpty(),
                        companyName = (data["companyName"] as? String)?.trim().orEmpty(),
                        companyCode = (data["companyCode"] as? String)?.trim().orEmpty(),
                        department = (data["department"] as? String)?.trim().orEmpty(),
                        division = (data["division"] as? String)?.trim().orEmpty(),
                        billingAddress = (data["billingAddress"] as? String)?.trim().orEmpty(),
                        deliveryAddress = (data["deliveryAddress"] as? String)?.trim().orEmpty(),
                        contactName = (data["contactName"] as? String)?.trim().orEmpty(),
                        contactPhone = (data["contactPhone"] as? String)?.trim().orEmpty(),
                        contactEmail = (data["contactEmail"] as? String)?.trim().orEmpty(),
                    )
                }
                .sortedBy { it.displayTitle.lowercase() }

            trySend(PresetStreamResult.Success(items))
        }

        awaitClose { registration.remove() }
    }

    override fun observeUserProfile(uid: String): Flow<ProfileStreamResult> = callbackFlow {
        val firestore = firestoreProvider()
        val registration = firestore.collection("users")
            .document(uid)
            .addSnapshotListener { doc, error ->
                if (error != null) {
                    trySend(
                        ProfileStreamResult.Failure(
                            permissionDenied = error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED,
                            detail = error.message ?: error.code.name,
                        ),
                    )
                    return@addSnapshotListener
                }
                val data = doc?.data
                if (data == null) {
                    trySend(ProfileStreamResult.Success(null))
                    return@addSnapshotListener
                }
                trySend(
                    ProfileStreamResult.Success(
                        UserProfileRecord(
                            uid = doc.id,
                            name = (data["name"] as? String)?.trim().orEmpty(),
                            email = (data["email"] as? String)?.trim().orEmpty(),
                            contact = (data["contact"] as? String)?.trim().orEmpty(),
                            company = (data["to"] as? String)?.trim().orEmpty(),
                            companyCode = (data["companyCode"] as? String)?.trim().orEmpty(),
                            attn = (data["attn"] as? String)?.trim().orEmpty(),
                            department = (data["department"] as? String)?.trim().orEmpty(),
                            division = (data["division"] as? String)?.trim().orEmpty(),
                            billingAddress = (data["billingAddress"] as? String)?.trim().orEmpty(),
                            financeOffice = FinanceOffice.from(
                                company = (data["to"] as? String)?.trim().orEmpty(),
                                email = data["financeEmail"],
                                approval = data["financeEmailApproval"],
                                nowMs = System.currentTimeMillis(),
                            ),
                            savedLocations = SavedLocation.listFrom(data["savedLocations"]),
                            muted = CustomerNotice.entries.filter { data[it.field] == false }.toSet(),
                        ),
                    ),
                )
            }

        awaitClose { registration.remove() }
    }
}
