package com.example.ashguard.core.security.storage

import com.example.ashguard.core.security.PinSecurityException

class PinAlreadySetException(
    message: String = "A PIN is already configured.",
) : PinSecurityException(message)
