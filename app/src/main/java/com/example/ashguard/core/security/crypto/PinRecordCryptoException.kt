package com.example.ashguard.core.security.crypto

import com.example.ashguard.core.security.PinSecurityException

class PinRecordCryptoException(
    message: String,
    cause: Throwable? = null,
) : PinSecurityException(message, cause)
