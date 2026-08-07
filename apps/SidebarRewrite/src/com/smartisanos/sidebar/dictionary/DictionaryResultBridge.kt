package com.smartisanos.sidebar.dictionary

import android.view.FooDisplayResultInfo

internal object DictionaryResultBridge {
    @Volatile
    private var showHandler: ((FooDisplayResultInfo?) -> Unit)? = null

    @Volatile
    private var dismissHandler: (() -> Unit)? = null

    fun install(
        show: (FooDisplayResultInfo?) -> Unit,
        dismiss: () -> Unit,
    ) {
        showHandler = show
        dismissHandler = dismiss
    }

    fun clear() {
        showHandler = null
        dismissHandler = null
    }

    fun show(result: FooDisplayResultInfo?) = showHandler?.invoke(result) ?: Unit

    fun dismiss() = dismissHandler?.invoke() ?: Unit
}
