package org.example

import kotlinx.coroutines.*
import kotlin.system.measureTimeMillis

fun main() = runBlocking {
    println("=== Kotlin CoroutineScope 벤치마크 ===")
    println()

    // 워밍업
    repeat(3) { experiment1() }

    println("── 실험 1: 병렬 API 호출 시뮬레이션 ──")
    val times1 = (1..5).map { measureTimeMillis { experiment1() } }
    println("CoroutineScope 병렬 처리 평균: ${times1.average().toLong()}ms")
    println()

    println("── 실험 2: 에러 전파 ──")
    experiment2()
    println()

    println("── 실험 3: 10만 개 동시 작업 ──")
    // 워밍업
    repeat(2) { experiment3Small() }
    val times3 = (1..5).map { measureTimeMillis { experiment3() } }
    println("CoroutineScope 10만 개 동시작업 평균: ${times3.average().toLong()}ms")
    println()

    println("── 실험 4: Blocking I/O 비교 ──")
    println("[4-a] delay() 사용 (non-blocking)")
    val times4a = (1..3).map { measureTimeMillis { experiment4NonBlocking() } }
    println("평균: ${times4a.average().toLong()}ms")
    println()

    println("[4-b] Thread.sleep() 사용 (blocking, Dispatchers.IO)")
    val times4b = (1..3).map { measureTimeMillis { experiment4Blocking() } }
    println("평균: ${times4b.average().toLong()}ms")
    println()

    println("── 실험 5: 취소 전파 ──")
    experiment5()
    println()
}

// 실험 1: 병렬 API 호출
suspend fun experiment1(): Triple<String, String, String> = coroutineScope {
    val user = async {
        delay(100)
        "UserData"
    }
    val orders = async {
        delay(100)
        "OrderData"
    }
    val products = async {
        delay(100)
        "ProductData"
    }
    Triple(user.await(), orders.await(), products.await())
}

// 실험 2: 에러 전파
suspend fun experiment2() {
    val elapsed = measureTimeMillis {
        try {
            coroutineScope {
                val task1 = async {
                    delay(200)
                    println("  [task1] 완료")
                    "task1 성공"
                }
                val task2 = async {
                    delay(50)
                    throw RuntimeException("task2에서 에러 발생!")
                }
                val task3 = async {
                    delay(200)
                    println("  [task3] 완료")
                    "task3 성공"
                }
                listOf(task1.await(), task2.await(), task3.await())
            }
        } catch (e: Exception) {
            println("  예외 캐치: ${e.message}")
        }
    }
    println("  소요 시간: ${elapsed}ms (task1, task3은 출력 안 됨 = 취소됨)")
}

// 실험 3: 대량 동시 작업
suspend fun experiment3(): Long = coroutineScope {
    val results = (1..100_000).map { i ->
        async {
            delay(1)
            i.toLong()
        }
    }.awaitAll()
    results.sum()
}

suspend fun experiment3Small(): Long = coroutineScope {
    val results = (1..1_000).map { i ->
        async {
            delay(1)
            i.toLong()
        }
    }.awaitAll()
    results.sum()
}

// 실험 4-a: Non-blocking I/O
suspend fun experiment4NonBlocking() = coroutineScope {
    val results = (1..10_000).map { i ->
        async {
            delay(10)
            i
        }
    }.awaitAll()
    results.size
}

// 실험 4-b: Blocking I/O (Dispatchers.IO)
suspend fun experiment4Blocking() = coroutineScope {
    val results = (1..10_000).map { i ->
        async(Dispatchers.IO) {
            @Suppress("BlockingMethodInNonBlockingContext")
            Thread.sleep(10)
            i
        }
    }.awaitAll()
    results.size
}

// 실험 5: 취소 전파
suspend fun experiment5() {
    val elapsed = measureTimeMillis {
        val parentJob = CoroutineScope(Dispatchers.Default).launch {
            coroutineScope {
                val child1 = launch {
                    try {
                        delay(5000)
                        println("  [child1] 완료") // 출력 안 됨
                    } catch (e: CancellationException) {
                        println("  [child1] 취소됨")
                    }
                }
                val child2 = launch {
                    try {
                        delay(5000)
                        println("  [child2] 완료") // 출력 안 됨
                    } catch (e: CancellationException) {
                        println("  [child2] 취소됨")
                    }
                }
            }
        }

        delay(100)
        parentJob.cancel()
        parentJob.join()
    }
    println("  부모 취소 후 자식들도 취소됨. 소요: ${elapsed}ms")
}
