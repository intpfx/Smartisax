# Sidebar dictionary runtime configuration

This candidate removes compiled-in Youdao credentials. Its debug APK and JVM
tests have been built locally; it is not a deployed service, device acceptance
result or rotated key.
It does not modify the dictionary popup, stale-result generation guard, language
auto-detection, v3 signing input, or basic.explains / translation result preference.

## Immediate incident response

Treat previously published credentials as compromised. The account owner must
revoke them in the provider console, review usage/billing, and create a separate
least-privilege replacement only if direct device access is acceptable. Rewriting
Git history does not revoke credentials or remove copies in forks, caches, old
APKs, ROMs, backups or already installed devices. Do not reuse the exposed values.
No provider console or live service was contacted for this candidate.

## Runtime behavior

The app reads dictionary-youdao.properties from its **credential-protected**
Context.noBackupFilesDir on every lookup. For the default Android user this is
normally /data/user/0/com.smartisanos.sidebar/no_backup/, but the actual app Context
is authoritative, especially for secondary users. It is not an asset, resource,
BuildConfig field, Gradle property, system property or environment variable.
No build-time injection is supported or needed.

The loader uses the normal application Context and refuses device-protected
storage. It also requires UserManager.isUserUnlocked to be true before reading
the file; a missing user service fails closed. This uses public Android APIs
available at the app's minimum SDK 24, without hidden storage-context APIs.

The file must be a regular non-symlink file, at most 4096 bytes, containing exactly
these two Java-properties keys, with the operator's newly issued ASCII
alphanumeric provider values:

    appKey=REPLACE_WITH_NEW_APP_KEY
    appSecret=REPLACE_WITH_NEW_APP_SECRET

This template is intentionally rejected until replaced. Do not commit the real
file: its basename is ignored by Git. Keep it outside the checkout, APK, ROM image,
CI variables/artifacts and logs. The loader rejects absent, unreadable, malformed,
oversized, blank, unexpected-key and recognizable placeholder configurations.
Escaped Java-properties values are supported; provider values must be ASCII
alphanumeric and 1–256 characters after parsing. There is no fallback credential.

Missing configuration, including credential-encrypted storage before first unlock,
returns no result without opening a network connection. The existing UI displays
“未找到释义”. The same UI is used for upstream errors; errors and credentials are
not logged. No query is sent while configuration is missing.

Configured lookups POST the same Youdao v3 form to the fixed HTTPS endpoint,
using platform certificate validation. Redirects are disabled, preventing signed
requests from being forwarded elsewhere. Connect/read timeouts remain six seconds.
Responses over 1 MiB are rejected. The secret is used locally to derive a signature
and is never included directly in the HTTP form. Query text and appKey necessarily
go to Youdao when the dictionary is used.

## Provisioning, rotation and removal

Provisioning is an operator action and requires separate device authorization.
This patch intentionally adds no exported configuration receiver, public file
picker, intent extra, cloud sync, device connection, or automated root command.

1. Revoke exposed keys first. Decide whether the direct-client risk below is
   acceptable, and obtain authorization to send selected text to Youdao.
2. Prepare the two-key file in a private location outside the repository using a
   secure editor. Do not put secret values in shell arguments/history.
3. On the explicitly authorized target, after first unlock, use a trusted local
   administrative provisioning mechanism to write the file atomically into the
   running app's credential-protected noBackupFilesDir. Use an app-owned private
   directory (0700), app-owned file (0600), and the correct Android SELinux label.
   Determine the actual installed package UID and path rather than assuming root
   ownership, a shared UID, or Android user 0. Do not stage it on shared storage.
   A production app will not necessarily support run-as. If an authorized
   provisioning path is unavailable, leave dictionary lookup disabled.
4. Independently verify owner/mode/SELinux label and path without dumping contents.
   After separate approval for a live query, test with a nonsensitive word. This
   source-only candidate does not establish that any device test passed.
5. Rotate by securely replacing the file atomically with newly issued values;
   each new lookup reloads it. Remove the file to disable subsequent lookups and
   revoke the old key at Youdao. An already in-flight lookup is not cancelled by
   removing/replacing configuration.
6. Securely remove temporary private copies under the operator's retention rules.
   noBackupFilesDir excludes Android backup, not privileged/root snapshots.

## Security boundary and preferred production architecture

App-private storage removes repository/APK exposure, but **does not make a vendor
secret safe from the device owner, root, a compromised process, instrumentation,
privileged backup tools, or another app sharing the installed UID**. The retained
stock system package may have sharing/privilege behavior different from the source
manifest. Check the actual installed identity before provisioning. Secrets exist
in process memory during signing. This direct-client mode is suitable only for a
trusted operator-controlled device and a separately scoped, revocable provider key.

For distribution, keep the provider secret on a server instead. Deploy an
authenticated, rate-limited HTTPS proxy with per-device revocable authorization,
bounded requests/responses, no query/secret logging by default, upstream budget
limits, and safe retention policies. Have it sign Youdao v3 requests server-side
and return the existing Youdao JSON schema to preserve dictionary parsing. Do not
replace the vendor secret with another shared compiled-in proxy token. A proxy
requires server deployment, authentication design, user consent to the additional
recipient, and a client endpoint/authentication change; none is implemented or
claimed by this minimal compatibility patch.

## Offline tests and release gates

Run from repository root in an already provisioned JDK/Android SDK/Gradle setup:

    ./gradlew :apps:SidebarRewrite:testDebugUnitTest --offline
    ./gradlew :apps:SidebarRewrite:assembleDebug --offline
    python3 -m unittest tests.test_sidebar_dictionary_configuration -v

DictionaryTransportTest uses an injected in-memory HttpURLConnection and fake
credentials, time and nonce. It tests missing/malformed files, symlink refusal,
no-network failure, short/long/Unicode v3 forms, POST/timeout/redirect settings,
upstream status rejection, bounded responses, runtime removal and blank input.
No test contacts Youdao or any device. Existing DictionaryResultPolicyTest covers
popup selection. Python checks are structural regression guards, not Kotlin
execution or Android acceptance.

In the isolated macOS validation environment, the four Python structural checks,
the JVM unit tests (including all six DictionaryTransportTest mock tests), and
the SidebarRewrite debug APK build passed using the installed Android SDK 35,
JDK 21 and Gradle 8.13. Production Kotlin compilation retains warnings-as-errors.
Mock transport tests do not contact Youdao or a device. The storage-context guards
have structural coverage; actual Android locked-user/storage behavior has not
been tested on a device. Obtain separate authorization before installation, ROM
integration or end-to-end provider/device tests.
