package grpcforumclient;

import com.google.protobuf.Empty;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import forum.*;

import java.util.Scanner;

public class ForumClient {
    // IP do serviço - por padrão localhost (máquina local)
    private static String svcIP = "localhost";
    // Porta do serviço - por padrão 8000
    private static int svcPort = 8000;

    // Stub bloqueante para chamadas síncronas (espera pela resposta antes de continuar)
    private static ForumGrpc.ForumBlockingStub blockingStub;
    // Stub assíncrono (não-bloqueante) para chamadas em que se recebe callbacks (continua sem esperar resposta)
    private static ForumGrpc.ForumStub noBlockStub;

    // Método principal - ponto de entrada da aplicação
    public static void main(String[] args) {

        try {
            // Se forem passados argumentos, usa-os como IP e porta (exemplo: java ForumClient 192.168.1.10 8000)
            if (args.length == 2) {
                svcIP = args[0];
                svcPort = Integer.parseInt(args[1]);
            }
            // Mensagem de ligação ao servidor
            System.out.println("\n Connect to " + svcIP + ":" + svcPort);

            // Cria um canal de comunicação com o servidor gRPC na máquina svcIP e porta svcPort
            // usePlaintext() significa que não usamos encriptação SSL/TLS (apenas para testes)
            ManagedChannel channel = ManagedChannelBuilder.forAddress(svcIP, svcPort).usePlaintext().build();

            // Criar stubs a partir do canal:
            // blockingStub - para operações síncronas (espera pela resposta)
            blockingStub = ForumGrpc.newBlockingStub(channel);
            // noBlockStub - para operações assíncronas (não espera pela resposta, usa callbacks)
            noBlockStub = ForumGrpc.newStub(channel);

            // Loop infinito do menu até o utilizador escolher sair (opção 99)
            while (true) {
                try {
                    // Mostra o menu e obtém a escolha do utilizador
                    int option = Menu();
                    // Executa a operação escolhida
                    switch (option) {
                        case 1:
                            // Subscreve a um tópico
                            Subscribe();
                            break;
                        case 2:
                            // Cancela subscrição a um tópico
                            UnSubscribe();
                            break;
                        case 3:
                            // Publica uma mensagem num tópico
                            Publish();
                            break;
                        case 4:
                            // Lista todos os tópicos disponíveis
                            listTopics();
                            break;
                        case 99:
                            // Sai da aplicação
                            System.exit(0);
                    }
                } catch (Exception ex) {
                    // Captura erros na execução das operações
                    System.out.println("Execution call Error!");
                    ex.printStackTrace();
                }
            }
        } catch (Exception ex) {
            // Erro não esperado na inicialização (conexão ao servidor, etc.)
            System.out.println("Unhandled exception");
            ex.printStackTrace();
        }
    }

    // Método para subscrever a um tópico
    private static void Subscribe() {

        // Pede ao utilizador o nome do tópico
        System.out.println("\nEnter topic name?");
        String topic = new Scanner(System.in).nextLine();

        // Pede ao utilizador o seu nome de utilizador
        System.out.println("\nEnter yur username?");
        String username = new Scanner(System.in).nextLine();

        // Chama o método topicSubscribe no servidor de forma assíncrona (não-bloqueante)
        // Usa o stub assíncrono (noBlockStub) para receber um stream contínuo de mensagens
        noBlockStub.topicSubscribe(
                // Constrói a mensagem SubscribeUnSubscribe com o utilizador e tópico
                SubscribeUnSubscribe.newBuilder().setUsrName(username).setTopicName(topic).build(),
                // Define callbacks para processar as mensagens que chegam do servidor
                new StreamObserver<ForumMessage>() {
                    @Override
                    // Chamado sempre que uma mensagem chega do servidor
                    public void onNext(ForumMessage msg) {
                        // Imprime a mensagem recebida no formato: utilizador [tópico]: mensagem
                        System.out.println(msg.getFromUser() + " [" + msg.getTopicName() + "]: " + msg.getTxtMsg());
                    }

                    @Override
                    // Chamado se ocorrer um erro durante o stream
                    public void onError(Throwable throwable) {
                        // Imprime a mensagem de erro
                        System.out.println(throwable.getMessage());
                    }

                    @Override
                    // Chamado quando o stream de mensagens termina
                    public void onCompleted() {
                        System.out.println("Subscription ended");
                    }

                });
    }

    // Método para cancelar subscrição de um tópico
    private static void UnSubscribe() {

        // Pede ao utilizador o nome do tópico
        System.out.println("\nEnter topic name to unsubscribe?");
        String topic = new Scanner(System.in).nextLine();

        // Pede ao utilizador o seu nome de utilizador
        System.out.println("\nEnter yur username to unsubscribe?");
        String username = new Scanner(System.in).nextLine();

        // Chama o método topicUnSubscribe no servidor de forma síncrona (bloqueante)
        // Usa o stub bloqueante (blockingStub) e espera pela resposta antes de continuar
        blockingStub.topicUnSubscribe(
                // Constrói a mensagem SubscribeUnSubscribe com o utilizador e tópico
                SubscribeUnSubscribe.newBuilder().setUsrName(username).setTopicName(topic).build());

        // Imprime confirmação de cancelamento de subscrição
        System.out.println("Unsubscribed from topic: " + topic);
    }

    // Método para publicar uma mensagem num tópico
    private static void Publish() {
        // Pede o nome do tópico onde se vai publicar a mensagem
        System.out.println("\nEnter topic name to publish?");
        String topic = new Scanner(System.in).nextLine();

        // Pede o nome de utilizador que envia a mensagem
        System.out.println("\nEnter yur username to publish?");
        String username = new Scanner(System.in).nextLine();

        // Pede o conteúdo da mensagem a publicar
        System.out.println("\nEnter message to publish?");
        String msg = new Scanner(System.in).nextLine();

        // Constrói a mensagem ForumMessage com os dados fornecidos
        // setTopicName() - define o nome do tópico
        // setFromUser() - define o utilizador que envia
        // setTxtMsg() - define o texto da mensagem
        ForumMessage forumMsg = ForumMessage.newBuilder().setTopicName(topic).setFromUser(username).setTxtMsg(msg).build();

        // Chama o método publishMessage no servidor de forma síncrona (bloqueante)
        // Usa o stub bloqueante (blockingStub) e espera pela resposta antes de continuar
        blockingStub.publishMessage(forumMsg);

        // Imprime confirmação de envio da mensagem
        System.out.println("Message published successfully!");
    }

    // Método para listar todos os tópicos disponíveis no servidor
    private static void listTopics() {
        // Chama o método getAllTopics no servidor de forma assíncrona (não-bloqueante)
        // Usa o stub assíncrono (noBlockStub) com um callback para receber a resposta
        noBlockStub.getAllTopics(
                // Envia um pedido vazio (Empty) ao servidor
                Empty.getDefaultInstance(),
                // Define callbacks para processar a resposta
                new StreamObserver<ExistingTopics>() {
                    @Override
                    // Chamado quando a resposta chega do servidor
                    public void onNext(ExistingTopics existingTopics) {
                        // Imprime o cabeçalho da lista de tópicos
                        System.out.println("Available topics:");
                        // Itera sobre a lista de nomes de tópicos retornados
                        for (String topic : existingTopics.getTopicNameList()) {
                            // Imprime cada nome de tópico com um hífen à frente
                            System.out.println("- " + topic);
                        }
                    }

                    @Override
                    // Chamado se ocorrer um erro durante o pedido
                    public void onError(Throwable t) {
                        // Imprime a mensagem de erro
                        System.out.println("Error fetching topics: " + t.getMessage());
                    }

                    @Override
                    // Chamado quando a operação é concluída com sucesso
                    public void onCompleted() {
                        // Imprime mensagem de conclusão
                        System.out.println("All topics listed");
                    }
                });
    }


    // Método para mostrar o menu e obter a opção do utilizador
    private static int Menu() {
        // Variável para armazenar a opção escolhida
        int op;
        // Cria um Scanner para ler entrada do utilizador
        Scanner scan = new Scanner(System.in);
        // Loop que continua enquanto a opção não for válida
        do {
            // Imprime uma linha em branco para separação visual
            System.out.println();
            // Imprime o título do menu
            System.out.println("MENU");
            // Opção 1: Subscrever a um tópico
            System.out.println(" 1 - subscribe");
            // Opção 2: Cancelar subscrição de um tópico
            System.out.println(" 2 - unsubscribe");
            // Opção 3: Publicar uma mensagem
            System.out.println(" 3 - publish");
            // Opção 4: Listar todos os tópicos
            System.out.println(" 4 - list topics");
            // Opção 99: Sair da aplicação
            System.out.println("99 - Exit");
            // Imprime outra linha em branco
            System.out.println();
            // Pede ao utilizador para escolher uma opção
            System.out.println("Choose an Option?");
            // Lê a opção inteira introduzida pelo utilizador
            op = scan.nextInt();
            // Valida se a opção está entre 1-4 ou é 99
        } while (!((op >= 1 && op <= 4) || op == 99));
        // Retorna a opção válida
        return op;
    }
}

