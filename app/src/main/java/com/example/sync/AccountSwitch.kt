package com.example.sync

/**
 * What a device must do with its local data when an account signs in, shared by the Android and
 * desktop sync engines so both behave the same.
 *
 * Local rows belong to the account that last synced on this device. Signing in to a different
 * account must not mix them into the new account: left in place, their unsynced changes (and
 * any later edit of them) would be uploaded into the other person's cloud space.
 */
enum class AccountSwitch {
    /** No account has synced here yet: everything created offline is uploaded to this account. */
    FIRST_ACCOUNT,

    /** The same account again: carry on incrementally. */
    SAME_ACCOUNT,

    /**
     * Another account synced here before: the previous account's local copy is removed (its
     * cloud copy stays in that account) and the new account starts from a full download.
     */
    OTHER_ACCOUNT;

    companion object {
        fun decide(previousUid: String?, newUid: String): AccountSwitch = when {
            previousUid.isNullOrEmpty() -> FIRST_ACCOUNT
            previousUid == newUid -> SAME_ACCOUNT
            else -> OTHER_ACCOUNT
        }
    }
}
