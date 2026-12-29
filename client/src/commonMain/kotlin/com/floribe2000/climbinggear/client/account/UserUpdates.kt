package com.floribe2000.climbinggear.client.account

import com.floribe2000.climbinggear.contract.account.UserInfo

/** Receives the current data of the signed-in user, for example after an admin role was granted. */
interface UserUpdates {
    fun onUserLoaded(user: UserInfo)
}
