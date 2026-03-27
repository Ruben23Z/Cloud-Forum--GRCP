package grpcserverapp;

/**
 * Implementação do serviço NumbersService definido no ficheiro protobuf.
 * Comentários adicionados linha-a-linha / por bloco para explicar o que cada parte faz.
 */

import io.grpc.Status;
import io.grpc.StatusException;
import io.grpc.stub.StreamObserver;
import servicestubs.*;


import java.util.Random;

public class NumbersServiceImpl extends NumbersServiceGrpc.NumbersServiceImplBase {

    // Construtor vazio (poderia inicializar recursos se necessário)
    public NumbersServiceImpl() {}

    // isAlive: método unário para verificar se o serviço está vivo
    @Override
    public void isAlive(ProtoVoid request, StreamObserver<TextMessage> responseObserver) {
        // Log no servidor para indicar que recebemos a chamada
        System.out.println("isAlive called!");
        // Envia uma resposta com texto "Service is alive"
        responseObserver.onNext(TextMessage.newBuilder().setTxt("Service is alive").build());
        // Indica que terminou (sem mais mensagens a enviar)
        responseObserver.onCompleted();
    }

    // getEvenNumbers: server-streaming que envia os primeiros N números pares
    @Override
    public void getEvenNumbers(IntNumber request, StreamObserver<IntNumber> responseObserver) {
        // Log para debug
        System.out.println("getEvenNumbers called!");
        // Validação: se o cliente pedir número negativo, envia erro gRPC
        if (request.getIntnumber() < 0) {
            responseObserver.onError(new StatusException(Status.INVALID_ARGUMENT.withDescription("Number < 0 !")));
            return; // Termina execução do método após enviar erro
        }
        // Inicializa contadores: count = quantos pares já enviados, evennumber = valor atual
        int count = 0;
        int evennumber = 2;
        // Loop até enviar N números pares pedidos
        for (; ; ) {
            // Envia um número par ao cliente (onNext envia cada mensagem do stream)
            responseObserver.onNext(IntNumber.newBuilder().setIntnumber(evennumber).build());
            // Incrementa o valor do número par para o próximo envio
            evennumber += 2;
            // Incrementa o contador de mensagens enviadas
            count++;
            // Se já enviou a quantidade solicitada, sai do loop
            if (count == request.getIntnumber()) break;
            // Simula tempo de processamento para demonstrar comportamento assíncrono
            simulateExecutionTime();
        }
        // Quando termina de enviar todos os números pares, sinaliza conclusão
        responseObserver.onCompleted();
    }

    // addSeqOfNumbers: client-streaming – o cliente envia vários IntNumber, o servidor retorna a soma
    @Override
    public StreamObserver<IntNumber> addSeqOfNumbers(StreamObserver<IntNumber> responseObserver) {
        // Log indicando que o servidor está pronto para receber um stream do cliente
        System.out.println("addSeqOfNumbers called! returned a stream to receive requests");
        // Retorna um StreamObserver que o runtime gRPC usa para encaminhar as mensagens do cliente
        return new StreamObserver<IntNumber>() {
            // Variável local para acumular a soma dos números recebidos
            int soma = 0; // To accumulate values

            @Override
            public void onNext(IntNumber intNumber) {
                // Recebe cada número enviado pelo cliente e acumula
                soma += intNumber.getIntnumber(); // Process request
            }

            @Override
            public void onError(Throwable throwable) {
                // Em caso de erro por parte do cliente, poderia registar/limpar recursos aqui
            }

            @Override
            public void onCompleted() {
                // Quando o cliente indica que terminou de enviar, envia a soma de volta
                System.out.println("client completed requests -> complete response");
                responseObserver.onNext(IntNumber.newBuilder().setIntnumber(soma).build());
                // Indica que terminou a resposta ao cliente
                responseObserver.onCompleted();
            }
        };
    }

    // multipleAdd: bidirectional streaming – cliente envia operações e servidor responde por cada operação
    @Override
    public StreamObserver<AddOperands> multipleAdd(StreamObserver<AddResult> responseObserver) {
        // Log para indicar recepção da chamada que retornará um stream para o cliente
        System.out.println("multipleAdd called! returned a stream to receive requests");
        // Retorna um StreamObserver para processar cada AddOperands recebido do cliente
        return new StreamObserver<AddOperands>() {
            @Override
            public void onNext(AddOperands addOperands) {
                // Quando recebe um par de operandos, calcula e cria um AddResult
                System.out.println("Operands of ID=" + addOperands.getAddID());
                AddResult result = AddResult.newBuilder()
                        .setAddID(addOperands.getAddID())
                        .setResult(addOperands.getOp1() + addOperands.getOp2())
                        .build();
                // Simula tempo de execução para mostrar interleaving
                simulateExecutionTime();
                System.out.println("  Result of ID=" + addOperands.getAddID() + " " + result.getResult());
                // Envia o resultado de volta ao cliente através do stream de resposta
                responseObserver.onNext(result);
            }
            @Override
            public void onError(Throwable throwable) {      }
            @Override
            public void onCompleted() {
                // Quando o cliente indica que terminou de enviar operações, indica conclusão
                System.out.println("client completed requests -> completed responses");
                responseObserver.onCompleted();
            }
        };
    }

    // findPrimes: server-streaming que envia todos os números primos no intervalo [start,end]
    @Override
    public void findPrimes(IntervalNumbers request, StreamObserver<IntNumber> responseObserver) {
        // Log com o intervalo recebido
        System.out.println("findPrimes called for interval [" + request.getStart() + ", " + request.getEnd() + "]");

        // Validação básica: valores não negativos e start <= end
        if (request.getStart() < 0 || request.getEnd() < 0 || request.getStart() > request.getEnd()) {
            // Envia erro de argumento inválido ao cliente se a validação falhar
            responseObserver.onError(new StatusException(Status.INVALID_ARGUMENT
                    .withDescription("Invalid interval: start or end < 0, or start > end")));
            return;
        }

        // Itera cada número do intervalo e testa primalidade
        for (int num = request.getStart(); num <= request.getEnd(); num++) {
            // Se for primo, envia imediatamente para o cliente (streaming)
            if (isPrime(num)) {
                responseObserver.onNext(IntNumber.newBuilder().setIntnumber(num).build());
                // Simula algum trabalho para permitir que respostas de diferentes chamadas se misturem
                simulateExecutionTime();
            }
        }
        // Depois de enviar todos os primos, sinaliza conclusão
        responseObserver.onCompleted();
    }

    // isPrime: verifica se num é primo (algoritmo O(sqrt(n)))
    private boolean isPrime(int num) {
        // Números inferiores a 2 não são primos
        if (num < 2) return false;
        // 2 é primo
        if (num == 2) return true;
        // Números pares maiores que 2 não são primos
        if (num % 2 == 0) return false;

        // Testa divisores ímpares até à raiz quadrada de num
        for (int i = 3; i * i <= num; i += 2) {
            if (num % i == 0) return false; // encontrou divisor -> não é primo
        }
        // Se não encontrou divisor, é primo
        return true;
    }


    // simulateExecutionTime: utilitário para introduzir atraso aleatório entre respostas
    private void simulateExecutionTime() {
        try {
            // sleep aleatório entre 200ms e 3000ms
            Thread.sleep(new Random().nextInt(2800) + 200);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }
}
