package grpcclientapp;

/**
 * Cliente interativo para o serviço NumbersService.
 * Comentários em pt-pt linha a linha / por bloco explicam o papel de cada parte.
 */

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import servicestubs.*;

import java.util.*;

public class Client {
    // IP do serviço (padrão localhost)
    private static String svcIP = "localhost";
    // Porta do serviço (padrão 8000)
    private static int svcPort = 8000;
    // Stub síncrono (bloqueante) para chamadas que retornam directamente
    private static NumbersServiceGrpc.NumbersServiceBlockingStub blockingStub;
    // Stub assíncrono (não-bloqueante) para chamadas em que se recebe callbacks
    private static NumbersServiceGrpc.NumbersServiceStub noBlockStub;

    // main: ponto de entrada do cliente
    static void main(String[] args) {
        try {
            // Se forem passados argumentos, usa-os como IP e porta
            if (args.length == 2) {
                svcIP = args[0]; svcPort = Integer.parseInt(args[1]);
            }
            // Mensagem simples de ligação
            System.out.println("connect to " + svcIP + ":" + svcPort);

            // Criar canal gRPC para comunicar com o servidor
            // usePlaintext() desliga TLS para testes locais
            ManagedChannel channel = ManagedChannelBuilder.forAddress(svcIP, svcPort)
                    .usePlaintext()
                    .build();

            // Criar stubs: blockingStub para chamadas síncronas, noBlockStub para async
            blockingStub = NumbersServiceGrpc.newBlockingStub(channel);
            noBlockStub = NumbersServiceGrpc.newStub(channel);

            // Loop principal do menu: mostra opções e processa escolha do utilizador
            while (true) {
                try {
                    int option = Menu(); // lê opção do utilizador
                    switch (option) {
                        case 1:
                            isAliveCall();  break; // chama isAlive (unário)
                        case 2:
                            getNevenNumbersSynchronousCall(); break; // server-stream sync
                        case 3:
                            getNevenNumbersAsynchronousCall(); break; // server-stream async
                        case 4:
                            addSequenceOfNumbersCall(); break; // client-stream
                        case 5:
                            bidirectionalStreamingCall(); break; // bidi-stream
                        case 6:
                            findPrimesCall(); break; // server-stream para primos (blocking)
                        case 99:  System.exit(0); // sair
                    }
                } catch (Exception ex) {
                    // Captura exceções das chamadas e imprime stack para debug
                    System.out.println("Execution call Error  !");
                    ex.printStackTrace();
                }
            }
        } catch (Exception ex) {
            // Erro não esperado na inicialização
            System.out.println("Unhandled exception");
            ex.printStackTrace();
        }
    }

    // isAliveCall: exemplo de chamada unária (cliente envia 1 request, servidor responde 1 mensagem)
    static void isAliveCall() {
        // Faz a chamada bloqueante ao servidor e imprime a resposta
        TextMessage reply = blockingStub.isAlive(ProtoVoid.newBuilder().build());
        System.out.println("Ping server:" + reply.getTxt());
    }

    // getNevenNumbersSynchronousCall: server-streaming com stub bloqueante
    static void getNevenNumbersSynchronousCall() { // get N even numbers
        try {
            // Pergunta ao utilizador quantos números pares quer obter
            int N = Integer.parseInt(read("How many even numbers?", new Scanner(System.in)));
            // Constrói a mensagem IntNumber com o pedido
            IntNumber intNumber=IntNumber.newBuilder().setIntnumber(N).build();
            // Chamada bloqueante que retorna um Iterator para o stream de respostas
            Iterator<IntNumber> iterator = blockingStub.getEvenNumbers(intNumber);
            // Itera por todos os resultados, bloqueando enquanto espera por cada resposta
            while (iterator.hasNext()) {
                System.out.println("Another even number: " + iterator.next().getIntnumber());
            }
        } catch(Exception ex) {
            System.out.println("Synchronous call error: "+ex.getMessage());
        }
    }

    // getNevenNumbersAsynchronousCall: server-streaming com stub não-bloqueante
    static void getNevenNumbersAsynchronousCall() throws InterruptedException {
        int N = Integer.parseInt(read("How many even numbers?", new Scanner(System.in)));
        // EvenNumbersStream implementa StreamObserver e trata callbacks onNext/onCompleted
        EvenNumbersStream evenStream = new EvenNumbersStream();
        // Envia pedido usando stub não-bloqueante; respostas chegam via callbacks
        noBlockStub.getEvenNumbers(IntNumber.newBuilder().setIntnumber(N).build(), evenStream);

        // EXPLICAÇÃO: A chamada acima é não-bloqueante -> o método retorna imediatamente.
        // O servidor vai enviar cada número par ao cliente usando o StreamObserver (evenStream.onNext).
        // Aqui o cliente pode "continuar a trabalhar" enquanto os dados chegam de forma assíncrona.
        // O laço abaixo é apenas um exemplo pedagógico que simula trabalho do cliente enquanto
        // aguarda a conclusão do stream. Ele verifica periodicamente se a stream terminou
        // (evenStream.isCompleted()). Enquanto não terminou, imprime uma mensagem e dorme 1s.
        // Em aplicações reais em vez de um print em loop, faria trabalho útil ou aguardaria via
        // mecanismos de sincronização (ex: CountDownLatch) ou continuaria a responder a UI.
        while (!evenStream.isCompleted()) {
            // Mensagem pedagogica que explica que o cliente está a fazer outro trabalho
            System.out.println("Continue working until receive all even numbers");
            // Pausa curta para não bombear o CPU com prints constantes
            Thread.sleep(1000); // simulador de processamento do cliente
        }
    }

    // addSequenceOfNumbersCall: exemplo de client-streaming (cliente envia vários dados; servidor responde 1 vez)
    static void addSequenceOfNumbersCall() {
        int N = Integer.parseInt(read("Enter N?", new Scanner(System.in)));
        // Cria StreamObserver para receber a resposta final do servidor
        StreamObserver<IntNumber> streamNumbers = noBlockStub.addSeqOfNumbers(new StreamObserver<>() {
            @Override
            public void onNext(IntNumber intNumber) {
                // Recebe o resultado final (soma)
                System.out.println("Add total: " + intNumber.getIntnumber());
            }

            @Override
            public void onError(Throwable throwable) {
                // Em caso de erro na stream
                System.out.println(throwable.getMessage());
            }

            @Override
            public void onCompleted() {
                // Quando o servidor termina e envia a resposta
                System.out.println("Add sequence completed");
            }
        });
        // Envia N números para o servidor via stream
        for (int i = 1; i <= N; i++) {
            streamNumbers.onNext(IntNumber.newBuilder().setIntnumber(i).build());
            System.out.println("sent number "+i);
        }
        // Indica que enviou todos os números
        streamNumbers.onCompleted();
    }

    // bidirectionalStreamingCall: exemplo de streaming bidirecional
    static void bidirectionalStreamingCall() {
        // Cria um StreamObserver para receber resultados do servidor
        StreamObserver<AddOperands> streamDoAddOperations = noBlockStub.multipleAdd(new StreamObserver<>() {
            @Override
            public void onNext(AddResult addResult) {
                // Recebe cada resultado calculado pelo servidor
                System.out.println("Add Result ID(" + addResult.getAddID() + ")=" + addResult.getResult());
            }
            @Override
            public void onError(Throwable throwable) {
                // Trata erro no stream
                System.out.println("onError:"+throwable.getMessage());
            }
            @Override
            public void onCompleted() {
                // Quando servidor termina de enviar respostas
                System.out.println("Add operations requests completed");
            }
        });
        // Exemplo: enviar 20 operações de soma para o servidor (client envia, server responde em paralelo)
        for (int i = 0; i < 20; i++) {
            int x = new Random().nextInt(10) + 1; // gera operandos aleatórios
            int y = new Random().nextInt(10) + 1;
            System.out.println("Call to operation:(" + "ID" + i + "," + x + "," + y + ")");
            AddOperands oper = AddOperands.newBuilder()
                    .setAddID("ID" + i).setOp1(x).setOp2(y)
                    .build();
            // Envia operação
            streamDoAddOperations.onNext(oper);
        }
        // Indica que terminou de enviar operações
        streamDoAddOperations.onCompleted();
    }

    // findPrimesCall: demonstra chamada server-streaming (bloqueante) para findPrimes
    static void findPrimesCall() {
        try {
            // Pergunta intervalo ao utilizador
            int start = Integer.parseInt(read("Enter start of interval?", new Scanner(System.in)));
            int end = Integer.parseInt(read("Enter end of interval?", new Scanner(System.in)));

            // Constrói request protobuf IntervalNumbers
            IntervalNumbers request = IntervalNumbers.newBuilder()
                    .setStart(start)
                    .setEnd(end)
                    .build();

            System.out.println("Finding primes in interval [" + start + ", " + end + "]");
            int primeCount = 0;

            // CHAMADA BLOQUEANTE: recebe um Iterator que itera sobre o stream de respostas
            // O método blockingStub.findPrimes(...) bloqueia enquanto espera por cada onNext do servidor.
            // Só depois de o servidor enviar onCompleted() é que o iterator termina.
            Iterator<IntNumber> iterator = blockingStub.findPrimes(request);
            // Itera por todos os primos enviados pelo servidor
            while (iterator.hasNext()) {
                int prime = iterator.next().getIntnumber();
                System.out.println("Prime found: " + prime);
                primeCount++;
            }
            System.out.println("Total primes found: " + primeCount);
        } catch(Exception ex) {
            System.out.println("Find primes call error: " + ex.getMessage());
        }
    }

    // Menu: mostra as opções e devolve a escolha do utilizador
    private static int Menu() {
        int op;
        Scanner scan = new Scanner(System.in);
        do {
            System.out.println();
            System.out.println("    MENU");
            System.out.println(" 1 - Case Unary call: server isAlive");
            System.out.println(" 2 - Case server stream: get N even numbers: Synchronous call");
            System.out.println(" 3 - Case server stream: get N even numbers: Asynchronous call");
            System.out.println(" 4 - Case client stream: add sequence of numbers between 1 and N");
            System.out.println(" 5 - Case bidirectional streaming (client and server): multiple add operations)");
            System.out.println(" 6 - Case server stream: find prime numbers in interval [start, end]");
            System.out.println("99 - Exit");
            System.out.println();
            System.out.println("Choose an Option?");
            op = scan.nextInt();
        } while (!((op >= 1 && op <= 6) || op == 99));
        return op;
    }

    // read: utilitário para ler uma linha do utilizador com mensagem
    private static String read(String msg, Scanner input) {
        System.out.println(msg);
        return input.nextLine();
    }
}
