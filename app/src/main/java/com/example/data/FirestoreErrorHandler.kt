package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
}

data class FirestoreErrorInfo(
    val error: String,
    val operationType: OperationType,
    val path: String?,
    val authInfo: AuthInfo,
)

data class AuthInfo(
    val userId: String?,
    val email: String?,
    val isEmailVerified: Boolean?,
    val isAnonymous: Boolean?,
    val tenantId: String?,
    val providerInfo: List<ProviderInfo>,
)

data class ProviderInfo(
    val providerId: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?,
)

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
): FirestoreErrorInfo {
    val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
    val user = auth?.currentUser
    val providers = user?.providerData?.map {
        ProviderInfo(
            providerId = it.providerId,
            displayName = it.displayName,
            email = it.email,
            photoUrl = it.photoUrl?.toString(),
        )
    } ?: emptyList()

    val info = FirestoreErrorInfo(
        error = error.message ?: error.toString(),
        operationType = operationType,
        path = path,
        authInfo = AuthInfo(
            userId = user?.uid,
            email = user?.email,
            isEmailVerified = user?.isEmailVerified,
            isAnonymous = user?.isAnonymous,
            tenantId = user?.tenantId,
            providerInfo = providers,
        ),
    )

    val json = JSONObject().apply {
        put("error", info.error)
        put("operationType", info.operationType.name)
        put("path", info.path ?: JSONObject.NULL)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", info.authInfo.userId ?: JSONObject.NULL)
                put("email", info.authInfo.email ?: JSONObject.NULL)
                put("isEmailVerified", info.authInfo.isEmailVerified ?: JSONObject.NULL)
                put("isAnonymous", info.authInfo.isAnonymous ?: JSONObject.NULL)
                put("tenantId", info.authInfo.tenantId ?: JSONObject.NULL)
                put(
                    "providerInfo",
                    JSONArray().apply {
                        info.authInfo.providerInfo.forEach { p ->
                            put(
                                JSONObject().apply {
                                    put("providerId", p.providerId)
                                    put("displayName", p.displayName ?: JSONObject.NULL)
                                    put("email", p.email ?: JSONObject.NULL)
                                    put("photoUrl", p.photoUrl ?: JSONObject.NULL)
                                },
                            )
                        }
                    },
                )
            },
        )
    }
    Log.e("FirestoreError", json.toString())
    return info
}
