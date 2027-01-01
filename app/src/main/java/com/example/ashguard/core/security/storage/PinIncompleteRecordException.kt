package com.example.ashguard.core.security.storage

import com.example.ashguard.core.security.PinSecurityException

class PinIncompleteRecordException(
    message: String = "PIN security record is incomplete.",
    cause: Throwable? = null,
) : PinSecurityException(message, cause)
