package com.code7.techupdates.domain

/**
 * A memo keyed by object identity (`===`), not `equals`: [Comment] is a data class, so equal
 * subtrees must still get separate entries and hashing must not walk the tree.
 */
internal interface IdentityCache<K : Any, V : Any> {
    operator fun get(key: K): V?

    operator fun set(
        key: K,
        value: V,
    )
}

/** Like `MutableMap.getOrPut`; inline so recursive callers do not use extra stack frames. */
internal inline fun <K : Any, V : Any> IdentityCache<K, V>.getOrPut(
    key: K,
    compute: () -> V,
): V = get(key) ?: compute().also { set(key, it) }

/** The JVM has `java.util.IdentityHashMap`; other platforms provide their own. */
internal expect fun <K : Any, V : Any> identityCache(): IdentityCache<K, V>
