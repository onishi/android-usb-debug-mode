package com.onishi.androidusbdebugmode

/**
 * 切替直後、OS 側の状態反映が追いつくまでの間はユーザーが選んだ値を表示し続けるための状態。
 * 観測値が目標値に一致するか、タイムアウトすると観測値の表示に戻る。
 */
class PendingToggleState(
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private var target: Boolean? = null
    private var startedAt: Long = 0L

    fun start(target: Boolean) {
        this.target = target
        startedAt = clock()
    }

    fun clear() {
        target = null
    }

    /** 観測値を受け取り、画面に表示すべき値を返す。 */
    fun resolve(observed: Boolean): Boolean {
        val pendingTarget = target ?: return observed
        if (observed == pendingTarget || clock() - startedAt >= timeoutMillis) {
            target = null
            return observed
        }
        return pendingTarget
    }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 5_000L
    }
}
