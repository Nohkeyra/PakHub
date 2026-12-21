package com.example.data.firebase

import com.example.core.config.BackendConfig
import com.example.domain.model.IntegrationStatus

/**
 * Boundary tracking live status of the existing production Firebase project
 * (`restoran-wawasan`) and Firestore `(default)` database.
 */
interface FirebaseIntegrationGateway {
    val projectId: String
    val databaseId: String
    val authStatus: IntegrationStatus
    val firestoreStatus: IntegrationStatus
}

class Phase2FirebaseIntegrationGateway : FirebaseIntegrationGateway {
    override val projectId: String = BackendConfig.FIREBASE_PROJECT_ID
    override val databaseId: String = BackendConfig.FIRESTORE_DATABASE_ID
    override val authStatus: IntegrationStatus = IntegrationStatus.Connected
    override val firestoreStatus: IntegrationStatus = IntegrationStatus.Connected
}
