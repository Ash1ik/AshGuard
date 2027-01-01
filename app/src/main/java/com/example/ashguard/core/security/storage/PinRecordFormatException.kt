package com.example.ashguard.core.security.storage

import com.example.ashguard.core.security.PinSecurityException

class PinRecordFormatException(
    message: String,
    cause: Throwable? = null,
) : PinSecurityException(message, cause)
