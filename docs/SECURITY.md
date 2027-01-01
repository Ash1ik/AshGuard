# AshGuard PIN Security Notes

This document records the security design decisions and validation steps for the PIN lock. It
describes the current implementation; it is not a claim of production readiness or of a completed
real-device security audit.

## PIN entropy limitation (F10)

AshGuard uses a six-digit numeric PIN. A uniformly chosen six-digit PIN has only \(10^6\)
possibilities, approximately **19.93 bits of entropy**. PBKDF2-HMAC-SHA256 with
600,000 iterations slows offline guessing, but it does **not** turn a six-digit PIN into a strong
password. Protection depends on both:

- Android Keystore protecting the encryption key and the encrypted PIN record, and
- the online attempt limiter (5 failed attempts, then a 30-second lockout), which serializes
  verification requests and persists attempt state.

The six-digit UX is intentionally kept unless a future product decision changes it. Do not claim
that PBKDF2 makes the PIN equivalent to a high-entropy password.

## Architecture and persistence (F2/F3)

- `PinAuthManager` owns the verification orchestration and a process-wide `Mutex` held across the
  complete lockout check, record retrieval, verification, and attempt-state update.
- `PinAttemptLimiter` owns the five-attempt/30-second policy, boundary validation, overflow-safe
  timing, and reboot handling. Its state transitions are serialized and write through
  `PinAttemptStore`.
- `DataStorePinAttemptStore` persists attempt state separately from the encrypted PIN record in
  Preferences DataStore file `datastore/pin_attempt_state.preferences_pb`.
- `PinRecordStore` remains responsible for the encrypted PIN record in
  `datastore/pin_security_records.preferences_pb`.
- `KeystoreManager` serializes key creation, retrieval, and deletion with a process-wide lock.
- PBKDF2, AES-GCM, and key operations invoked by `PinAuthManager`/`PinSetupManager` run on a
  configurable background dispatcher (default `Dispatchers.Default`), not the main thread.

### Lockout and reboot semantics

- Lockout deadlines use `SystemClock.elapsedRealtime()`, stored as milliseconds.
- `AndroidPinAttemptTimeSource` reads `Settings.Global.BOOT_COUNT` as the boot-session marker. If
  the marker is unavailable (for example a `SecurityException`), it returns `null`; it does not
  reset state.
- Failed attempts persist across process death, force-stop, and reboot.
- If a lockout is active and a **known different boot session** is detected on first access after
  reboot, the full 30-second lockout is restarted and the new deadline/boot marker is persisted.
  This is conservative: even an old lockout that had already expired before shutdown may impose
  one additional 30-second wait rather than risk bypassing the lockout.
- If a boot marker is unavailable, the persisted elapsed-realtime deadline is evaluated
  conservatively. A reset clock cannot shorten a real-time lockout; in the worst case it can only
  keep the user locked out longer. It cannot silently bypass an active lockout.
- When a lockout expires, the failed-attempt count remains at the maximum (remaining attempts are
  zero). The next incorrect PIN enters a full lockout immediately; a correct PIN resets the count
  and clears lockout state.
- Missing, malformed, or unsupported-schema attempt state fails closed with
  `PinAttemptStorageException`; it is not silently reset.

### Storage/crypto error boundaries (F4/F5)

- PIN record presence: both IV and ciphertext absent means no PIN; both present is normal; exactly
  one present throws `PinIncompleteRecordException` and preserves the partial data.
- AES-GCM IV length (12 bytes) and minimum ciphertext length (16-byte authentication tag) are
  validated before decryption.
- Crypto failures, including `AEADBadTagException` and wrong keys, are wrapped in
  `PinRecordCryptoException` with the original cause preserved. Malformed record bytes throw
  `PinRecordFormatException`; DataStore I/O/corruption throws `PinRecordStorageException` or
  `PinAttemptStorageException` with the original cause.
- All of these extend `PinSecurityException`. `PinAuthManager` propagates them and never turns them
  into `InvalidPin` or `PinNotSet`; the authentication/UI boundary must catch
  `PinSecurityException` separately from ordinary PIN results. Corrupted records are never
  silently deleted or overwritten.

## Sensitive buffers and record immutability (F7)

`PinSecurityRecord` defensively copies salt and derived-hash arrays on construction, getters, and
`copy`, and preserves content equality/hash semantics. Temporary derived hashes, plaintext record
buffers, `PBEKeySpec` passwords, and local char arrays are cleared with `fill(0)`/`clearPassword()`
in `finally` blocks where practical.

These are best-effort mitigations on the JVM/ART: `String` is immutable, garbage collection and
runtime/keystore copies may retain data, and JVM zeroization cannot be guaranteed. Entered PIN
strings are never logged.

## Android Keystore hardening decision (F8)

- **User authentication:** not enabled. AshGuard has its own PIN app lock; requiring system
  authentication/biometrics per operation would add a second authentication factor and potentially
  invalidate/block the key on lock-screen changes without being part of this threat model.
- **Device-unlocked-only (`setUnlockedDeviceRequired`):** not enabled. AshGuard is foreground UI
  protected by the PIN and device FBE already covers locked-device storage; adding this on API 28+
  would introduce device/API-specific usability and recovery behavior without a demonstrated need.
- **StrongBox / hardware backing:** on API 28+, key creation first attempts
  `setIsStrongBoxBacked(true)` and falls back to standard AndroidKeyStore when the platform throws
  `ProviderException` (including `StrongBoxUnavailableException`). This is an optional hardening
  attempt with standard AndroidKeyStore fallback. Hardware backing is **not guaranteed or claimed**
  without inspecting `KeyInfo`/security level on the specific device. Existing keys are reused and
  not migrated or silently deleted.
- Key loss or expiration is surfaced as a security exception (`KeystoreException` or
  `PinRecordCryptoException` with the provider cause); no automatic key rotation or deletion of
  the encrypted record occurs.

## Backup and restore exclusions (F6)

The actual Preferences DataStore files are:

- `datastore/pin_security_records.preferences_pb`
- `datastore/pin_attempt_state.preferences_pb`

Both are excluded as `domain="file"` in:

- `app/src/main/res/xml/backup_rules.xml` (`full-backup-content`, API 30 and lower), and
- `app/src/main/res/xml/data_extraction_rules.xml` under both `<cloud-backup>` and
  `<device-transfer>` (API 31+).

Other app data can still be backed up (`android:allowBackup="true"` remains). JVM test
`BackupConfigurationTest` verifies both XML files exclude both DataStore file names from cloud
backup and device transfer.

Device validation still required: run Auto Backup/D2D transfer scenarios on API 30 and API 31+
test devices (for example with `bmgr backupnow`/`bmgr restore` on a debug build) and verify neither
PIN DataStore file is included or restored, and that a restored install without the PIN DataStore
asks for PIN setup rather than trusting restored attempt state.

## Immediate background locking

`MainActivity` registers a `PinAppLifecycleObserver` with its Android `Lifecycle`. The observer
uses the Activity's start/stop visibility boundary:

- `onStart` confirms foreground so the ViewModel may accept PIN input and activate a session.
- `onStop` (and non-configuration `onDestroy`) calls `PinLockViewModel.onAppBackgrounded()`, which
  synchronously moves the UI state to `Checking`, clears PIN char buffers, stops the lockout
  countdown, and increments a session epoch. Protected destinations therefore cannot render and
  restored routes are ignored. Duplicate callbacks for the same background transition are
  idempotent and do not advance the epoch or reset state again.
- Configuration-change recreation (`isChangingConfigurations && !isFinishing`) is skipped so the
  retained ViewModel stays unlocked across rotation. Finishing the Activity is never treated as a
  configuration change, so it still locks/invalidates the session.
- `onPause` is intentionally not treated as background: transient overlays and an unfocused but
  still-visible multi-window pane keep the Activity started. Minimizing or hiding the Activity
  delivers `onStop` and locks.

The lifecycle state defaults to not-foreground (fail-closed). If the foreground signal has not been
received, PIN input is ignored and an authentication result cannot activate an unlocked session.

An in-flight verification or setup operation is allowed to finish so failed-attempt and lockout
accounting is not lost. Its result is checked against the session epoch under the ViewModel
monitor and is ignored if a background lock happened. If the app returns before that operation
finishes, a foreground refresh is deferred until it completes and then re-reads the encrypted
record and persistent attempt status. Returning to the foreground therefore shows authentication
(or a still-active lockout); the background lock never resets the PIN record, failed-attempt count,
or lockout deadline. The lockout countdown derives remaining time from the same monotonic
elapsed-realtime source used by the limiter, while the persistent `PinAttemptLimiter` remains
authoritative for enforcement on every submission and foreground revalidation. Unlocked state is
not persisted across process death and a new ViewModel always starts in `Checking`/locked state.

Screen-off/device-lock and Home/task-switch behavior rely on Android delivering `onStop`; the
automated tests cover the observer mapping through `ActivityScenario` stop/start, pause-only,
configuration recreation, finishing the Activity, and deterministic ViewModel lifecycle/race and
countdown-timing tests. Physical power-button,
recents, multi-window hardware, and real process-death scenarios on representative devices remain
device-validation items.

## Testing and remaining validation

JVM unit tests use real Preferences DataStore instances with temporary files and software AES keys
with mocked `KeystoreManager`; they do not prove Android Keystore/StrongBox security, TEE behavior,
real reboot behavior, or backup transport behavior. Instrumentation tests exercise real Android
Keystore and DataStore file locations on a connected device. StrongBox availability and
hardware-backed key info, actual process death/force-stop, real device reboot, and Auto Backup/D2D
restore must be validated on representative devices before making production claims.
