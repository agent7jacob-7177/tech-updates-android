package com.code7.techupdates.domain

import java.util.IdentityHashMap

internal actual fun <K : Any, V : Any> identityCache(): IdentityCache<K, V> =
    object : IdentityCache<K, V> {
        private val map = IdentityHashMap<K, V>()

        override fun get(key: K): V? = map[key]

        override fun set(
            key: K,
            value: V,
        ) {
            map[key] = value
        }
    }
