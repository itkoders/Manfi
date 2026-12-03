package com.example.data.remote

import android.util.Log

enum class NeonOperationType {
    CREATE,
    GET,
    LIST,
    UPDATE,
    DELETE,
    WRITE
}

fun logNeonError(error: Exception, operationType: NeonOperationType, tableOrPath: String) {
    Log.e("NeonDatabase", "Neon error [$operationType] on $tableOrPath: ${error.localizedMessage}", error)
}
