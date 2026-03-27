package grpcclientapp;

/**
 * Cliente assíncrono para a operação findPrimes.
 *
 * Comentários em pt-pt por bloco e dentro dos métodos explicam as operações:
 * - Criação do canal
 * - Criação do stub não-bloqueante
 * - Envio de 5 pedidos em paralelo
 * - Tratamento de callbacks onNext/onError/onCompleted
 * - Sincronização com CountDownLatch
 */

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import servicestubs.*;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class FindPrimesAsyncClient {
    // IP e porta do serviço
    private static String svcIP = "localhost";
    private static int svcPort = 8000;
    // Stub não-bloqueante para chamadas assíncronas
    private static NumbersServiceGrpc.NumbersServiceStub noBlockStub;

    // main: cria canal e stub, e executa o teste
    static void main(String[] args) throws InterruptedException {
        try {
            // Permite passar IP e porta via argumentos
            if (args.length == 2) {
                svcIP = args[0];
                svcPort = Integer.parseInt(args[1]);
            }
            System.out.println("Connecting to " + svcIP + ":" + svcPort);

            // Cria ManagedChannel sem TLS para testes locais
            ManagedChannel channel = ManagedChannelBuilder.forAddress(svcIP, svcPort)
                    .usePlaintext()
                    .build();

            // Obtém stub não-bloqueante (newStub)
            noBlockStub = NumbersServiceGrpc.newStub(channel);

            // Executa o teste que envia 5 pedidos em paralelo
            testFindPrimesAsync();

            // Fecha o canal quando terminar
            channel.shutdown();

        } catch (Exception ex) {
            System.out.println("Error: " + ex.getMessage());
            ex.printStackTrace();
        }
    }

    // testFindPrimesAsync: faz 5 chamadas não-bloqueantes e espera as respostas
    static void testFindPrimesAsync() throws InterruptedException {
        System.out.println("\n=== Testing findPrimes with 5 concurrent async calls ===");
        System.out.println("Finding primes in intervals: [1-100], [101-200], [201-300], [301-400], [401-500]\n");

        // CountDownLatch para sincronizar as 5 chamadas e esperar até todas terminarem
        CountDownLatch latch = new CountDownLatch(5);

        // Intervalos de 100 números
        int[][] intervals = {
            {1, 100},
            {101, 200},
            {201, 300},
            {301, 400},
            {401, 500}
        };

        // Marca tempo inicial para medir desempenho total
        long startTime = System.currentTimeMillis();

        // Loop que envia 5 pedidos sem bloquear
        for (int i = 0; i < 5; i++) {
            final int intervalNum = i + 1; // índice humano (1..5)
            final int start = intervals[i][0];
            final int end = intervals[i][1];

            // Constrói a mensagem IntervalNumbers
            IntervalNumbers request = IntervalNumbers.newBuilder()
                    .setStart(start)
                    .setEnd(end)
                    .build();

            // Envia pedido de forma não-bloqueante: respostas chegam via callbacks
            noBlockStub.findPrimes(request, new StreamObserver<IntNumber>() {
                // Contador local de primos recebidos para este intervalo
                private int primeCount = 0;

                @Override
                public void onNext(IntNumber intNumber) {
                    // Sempre que o servidor envia um primo, incrementa contador e imprime
                    primeCount++;
                    System.out.println("Interval " + intervalNum + " [" + start + "-" + end + "]: Found prime " + intNumber.getIntnumber());
                }

                @Override
                public void onError(Throwable throwable) {
                    // Em caso de erro nesta chamada, regista e decrementa o latch para não bloquear indefinidamente
                    System.out.println("Interval " + intervalNum + " ERROR: " + throwable.getMessage());
                    latch.countDown();
                }

                @Override
                public void onCompleted() {
                    // Quando o servidor termina de enviar primos para este pedido, imprime resumo e decrementa o latch
                    System.out.println("Interval " + intervalNum + " [" + start + "-" + end + "]: COMPLETED with " + primeCount + " primes found");
                    latch.countDown();
                }
            });

            // Mensagem que mostra que a chamada foi enviada sem bloqueio
            System.out.println("Call " + intervalNum + " sent (non-blocking) - continuing to next call immediately...");
        }

        // Depois de enviar as 5 chamadas, aguarda até que todas terminem ou ocorra timeout
        System.out.println("\nWaiting for all 5 async calls to complete...");
        boolean completed = latch.await(30, TimeUnit.SECONDS);

        long endTime = System.currentTimeMillis();
        long elapsedTime = endTime - startTime;

        // Informa se as 5 chamadas terminaram antes do timeout
        if (completed) {
            System.out.println("\n✓ All 5 async calls completed successfully!");
        } else {
            System.out.println("\n✗ Timeout waiting for calls to complete");
        }

        // Exibe tempo total gasto para processar as 5 chamadas
        System.out.println("Total time: " + elapsedTime + " ms");
    }
}
