package org.example;

import java.util.ArrayList;
import java.util.concurrent.StructuredTaskScope;

public class StructuredTaskScopeBenchmark {

    public static void main(String[] args) throws Exception {
        System.out.println("=== Java StructuredTaskScope 벤치마크 ===");
        System.out.println();

        // 워밍업
        for (int i = 0; i < 3; i++) experiment1();

        System.out.println("── 실험 1: 병렬 API 호출 시뮬레이션 ──");
        long[] times1 = new long[5];
        for (int i = 0; i < 5; i++) {
            long start = System.currentTimeMillis();
            experiment1();
            times1[i] = System.currentTimeMillis() - start;
        }
        System.out.println("StructuredTaskScope 병렬 처리 평균: " + average(times1) + "ms");
        System.out.println();

        System.out.println("── 실험 2: 에러 전파 ──");
        experiment2();
        System.out.println();

        System.out.println("── 실험 3: 10만 개 동시 작업 ──");
        // 워밍업
        for (int i = 0; i < 2; i++) experiment3Small();
        long[] times3 = new long[5];
        for (int i = 0; i < 5; i++) {
            long start = System.currentTimeMillis();
            experiment3();
            times3[i] = System.currentTimeMillis() - start;
        }
        System.out.println("StructuredTaskScope 10만 개 동시작업 평균: " + average(times3) + "ms");
        System.out.println();

        System.out.println("── 실험 4: Blocking I/O (Thread.sleep) ──");
        long[] times4 = new long[3];
        for (int i = 0; i < 3; i++) {
            long start = System.currentTimeMillis();
            experiment4();
            times4[i] = System.currentTimeMillis() - start;
        }
        System.out.println("StructuredTaskScope (virtual threads) 평균: " + average(times4) + "ms");
        System.out.println();

        System.out.println("── 실험 5: 취소 전파 ──");
        experiment5();
        System.out.println();
    }

    // 실험 1: 병렬 API 호출
    static void experiment1() throws Exception {
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            var user = scope.fork(() -> {
                Thread.sleep(100);
                return "UserData";
            });
            var orders = scope.fork(() -> {
                Thread.sleep(100);
                return "OrderData";
            });
            var products = scope.fork(() -> {
                Thread.sleep(100);
                return "ProductData";
            });

            scope.join();
            scope.throwIfFailed();

            // 결과 사용
            String result = user.get() + ", " + orders.get() + ", " + products.get();
        }
    }

    // 실험 2: 에러 전파
    static void experiment2() {
        long start = System.currentTimeMillis();
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            var task1 = scope.fork(() -> {
                Thread.sleep(200);
                System.out.println("  [task1] 완료");
                return "task1 성공";
            });
            var task2 = scope.fork(() -> {
                Thread.sleep(50);
                throw new RuntimeException("task2에서 에러 발생!");
            });
            var task3 = scope.fork(() -> {
                Thread.sleep(200);
                System.out.println("  [task3] 완료");
                return "task3 성공";
            });

            scope.join();
            scope.throwIfFailed();
        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - start;
            System.out.println("  예외 캐치: " + e.getMessage());
            System.out.println("  소요 시간: " + elapsed + "ms (task1, task3은 출력 안 됨 = 취소됨)");
        }
    }

    // 실험 3: 대량 동시 작업
    static void experiment3() throws Exception {
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            var subtasks = new ArrayList<StructuredTaskScope.Subtask<Long>>();
            for (int i = 1; i <= 100_000; i++) {
                final long num = i;
                subtasks.add(scope.fork(() -> {
                    Thread.sleep(1);
                    return num;
                }));
            }
            scope.join();
            scope.throwIfFailed();

            long sum = subtasks.stream()
                    .mapToLong(StructuredTaskScope.Subtask::get)
                    .sum();
        }
    }

    static void experiment3Small() throws Exception {
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            for (int i = 1; i <= 1_000; i++) {
                final long num = i;
                scope.fork(() -> {
                    Thread.sleep(1);
                    return num;
                });
            }
            scope.join();
            scope.throwIfFailed();
        }
    }

    // 실험 4: Blocking I/O
    static void experiment4() throws Exception {
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            for (int i = 1; i <= 10_000; i++) {
                final int num = i;
                scope.fork(() -> {
                    Thread.sleep(10);
                    return num;
                });
            }
            scope.join();
            scope.throwIfFailed();
        }
    }

    // 실험 5: ShutdownOnSuccess - 가장 빠른 결과 하나만 취하기
    static void experiment5() throws Exception {
        long start = System.currentTimeMillis();
        try (var scope = new StructuredTaskScope.ShutdownOnSuccess<String>()) {
            scope.fork(() -> {
                Thread.sleep(300);
                System.out.println("  [task1] 완료 (300ms)");
                return "task1 결과";
            });
            scope.fork(() -> {
                Thread.sleep(100);
                System.out.println("  [task2] 완료 (100ms)");
                return "task2 결과";
            });
            scope.fork(() -> {
                Thread.sleep(500);
                System.out.println("  [task3] 완료 (500ms)");
                return "task3 결과";
            });

            scope.join();
            String fastest = scope.result();
            long elapsed = System.currentTimeMillis() - start;
            System.out.println("  가장 빠른 결과: " + fastest);
            System.out.println("  소요 시간: " + elapsed + "ms (나머지는 자동 취소)");
        }
    }

    private static long average(long[] arr) {
        long sum = 0;
        for (long v : arr) sum += v;
        return sum / arr.length;
    }
}
