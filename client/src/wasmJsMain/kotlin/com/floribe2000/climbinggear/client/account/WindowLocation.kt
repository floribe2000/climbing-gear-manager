package com.floribe2000.climbinggear.client.account

import kotlinx.browser.window

class WindowLocation : BrowserLocation {
    override val href: String get() = window.location.href

    override val origin: String get() = window.location.origin

    override fun navigateTo(url: String) = window.location.assign(url)

    override fun reload() = window.location.reload()
}
