package org.junit

/** Android 쪽 테스트를 고치지 않고 iOS에서도 돌리기 위한 이름표. */
typealias Test = kotlin.test.Test
typealias After = kotlin.test.AfterTest

object Assert {
    fun assertEquals(a: Any?, b: Any?) = kotlin.test.assertEquals(a, b)
    fun assertEquals(m: String, a: Any?, b: Any?) = kotlin.test.assertEquals(a, b, m)
    fun assertEquals(a: Float, b: Float, d: Float) = kotlin.test.assertEquals(a, b, d)
    fun assertEquals(m: String, a: Float, b: Float, d: Float) = kotlin.test.assertEquals(a, b, d, m)
    fun assertNotEquals(a: Any?, b: Any?) = kotlin.test.assertNotEquals(a, b)
    fun assertTrue(v: Boolean) = kotlin.test.assertTrue(v)
    fun assertTrue(m: String, v: Boolean) = kotlin.test.assertTrue(v, m)
    fun assertFalse(v: Boolean) = kotlin.test.assertFalse(v)
    fun assertFalse(m: String, v: Boolean) = kotlin.test.assertFalse(v, m)
    fun assertNull(v: Any?) = kotlin.test.assertNull(v)
    fun assertNull(m: String, v: Any?) = kotlin.test.assertNull(v, m)
    fun assertNotNull(v: Any?) { kotlin.test.assertNotNull(v) }
    fun assertNotNull(m: String, v: Any?) { kotlin.test.assertNotNull(v, m) }
}
