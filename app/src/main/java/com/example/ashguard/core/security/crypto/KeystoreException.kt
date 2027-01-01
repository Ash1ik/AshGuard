package com.example.ashguard.core.security.crypto

import com.example.ashguard.core.security.PinSecurityException

class KeystoreException(
    message: String,
    cause: Throwable? = null,
) : PinSecurityException(message, cause)
