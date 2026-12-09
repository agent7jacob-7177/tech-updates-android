package com.code7.techupdates.domain

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.identityHashCode

internal actual fun <K : Any, V : Any> identityCache(): IdentityCache<K, V> =
    object : IdentityCache<K, V> {
        private val map = HashMap<IdentityKey<K>, V>()

        override fun get(key: K): V? = map[IdentityKey(key)]

        override fun set(
            key: K,
            value: V,
        ) {
            map[IdentityKey(key)] = value
        }
    }

/** Compares and hashes [value] by identity. */
private class IdentityKey<T : Any>(
    val value: T,
) {
    override fun equals(other: Any?): Boolean = other is IdentityKey<*> && other.value === value

    @OptIn(ExperimentalNativeApi::class)
    override fun hashCode(): Int = value.identityHashCode()
}
