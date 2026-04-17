package grpcforumclient;

import com.google.cloud.ReadChannel;
import com.google.protobuf.Empty;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import forum.*;

import com.google.cloud.storage.*;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Scanner;

/**
 * Aplicação Cliente gRPC para o ecossistema Forum.
 * Permite a interatividade do utilizador com o servidor através de uma interface de consola (CLI).
 */
public class ForumClient {

    // Configurações padrão para o endereçamento do serviço (Service Endpoint)
    private static String svcIP = "localhost";
    private static int svcPort = 8000;

    // Scanner global para reutilização de recursos e facilitar a gestão de entrada
    private static final Scanner scan = new Scanner(System.in);

    // Abstrações gRPC (Stubs) para comunicação síncrona e assíncrona
    private static ForumGrpc.ForumBlockingStub blockingStub;
    private static ForumGrpc.ForumStub noBlockStub;
    private static Storage storage;

    /**
     * Ponto de entrada da aplicação cliente.
     */
    public static void main(String[] args) {

        System.out.println("=====================================================");
        System.out.println("   ISEL - Computação na Nuvem - gRPC Forum Client    ");
        System.out.println("=====================================================");

        try {
            // Processamento de argumentos de linha de comando para definição do IP/Porto
            if (args.length == 2) {
                svcIP = args[0];
                svcPort = Integer.parseInt(args[1]);
            }

            System.out.println("[INFO] Tentativa de conexão ao endpoint: " + svcIP + ":" + svcPort);

            // Instanciação do canal de comunicação (ManagedChannel)
            // .usePlaintext() é utilizado para simplificação acadêmica (sem TLS/SSL)
            ManagedChannel channel = ManagedChannelBuilder.forAddress(svcIP, svcPort).usePlaintext().build();

            // Inicialização dos stubs para invocação de procedimentos remotos
            blockingStub = ForumGrpc.newBlockingStub(channel);
            noBlockStub = ForumGrpc.newStub(channel);
            storage = StorageOptions.getDefaultInstance().getService();

            System.out.println("[SUCCESS] Canal de comunicação estabelecido.");

            // Ciclo de vida da interface de utilizador (Menu interativo)
            while (true) {
                try {
                    int option = Menu();
                    System.out.println("-----------------------------------------------------");
                    switch (option) {
                        case 1:
                            Subscribe();
                            break;
                        case 2:
                            UnSubscribe();
                            break;
                        case 3:
                            Publish();
                            break;
                        case 4:
                            listTopics();
                            break;
                        case 99:
                            System.out.println("[INFO] Encerrando sessão. Até breve!");
                            channel.shutdown(); // Encerramento gracioso do canal
                            System.exit(0);
                    }
                } catch (io.grpc.StatusRuntimeException e) {
                    // Tratamento específico para erros originados no servidor gRPC (e.g. PERMISSION_DENIED)
                    System.err.println("[REMOTE ERROR] O servidor recusou a operação: " + e.getStatus().getDescription());
                } catch (Exception ex) {
                    System.err.println("[LOCAL ERROR] Falha na execução da operação: " + ex.getMessage());
                }
            }
        } catch (Exception ex) {
            System.err.println("[CRITICAL] Falha inesperada durante a inicialização do cliente:");
            ex.printStackTrace();
        }
    }


    /**
     * Realiza a subscrição num tópico para receção de eventos em tempo real.
     */
    private static void Subscribe() {
        System.out.print("Introduza o identificador do tópico: ");
        String topic = scan.nextLine();

        System.out.print("Introduza o seu nome de utilizador: ");
        String username = scan.nextLine();

        System.out.println("[INFO] A aguardar notificações do tópico [" + topic + "]...");

        // Invocação assíncrona (Stream de servidor)
        noBlockStub.topicSubscribe(SubscribeUnSubscribe.newBuilder().setUsrName(username).setTopicName(topic).build(), new StreamObserver<ForumMessage>() {
            @Override
            public void onNext(ForumMessage msg) {
                // Formatação de output para mensagens recebidas via broadcast
                if (msg.getTxtMsg().contains(";")) {
                    String[] separado = msg.getTxtMsg().split(";", 3);
                    if (separado.length == 3) {
                        String msgContent1 = separado[0];
                        String bucketNameMsg = separado[1];
                        String blobNameMsg = separado[2];
                        System.out.println("[MENSAGEM] " + msg.getFromUser() + " >> " + msgContent1);
                        try {
                            downloadBlobFromBucket(bucketNameMsg, blobNameMsg);
                            System.out.println("[DOWNLOAD] " + blobNameMsg + " foi guardado");
                            System.out.print("Selecione opção (MENU ativo): ");
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    } else {
                        System.out.println("[AVISO] Estrutura de mensagem inválida.");
                        return;
                    }
                } else {
                    System.out.println("\n[MENSAGEM] " + msg.getFromUser() + " @ " + msg.getTopicName() + " >> " + msg.getTxtMsg());
                    System.out.print("Selecione opção (MENU ativo): "); // Re-prompt visual
                }
            }

            @Override
            public void onError(Throwable t) {
                System.err.println("\n[ERROR] Fluxo de subscrição interrompido: " + t.getMessage());
            }

            @Override
            public void onCompleted() {
                System.out.println("\n[INFO] O stream do tópico [" + topic + "] foi finalizado pelo servidor.");
            }
        });
    }


    /**
     * Cancela uma subscrição previamente estabelecida.
     */
    private static void UnSubscribe() {
        System.out.print("Tópico para cancelar subscrição: ");
        String topic = scan.nextLine();

        System.out.print("Nome de utilizador: ");
        String username = scan.nextLine();

        // Invocação síncrona (Bloqueante)
        blockingStub.topicUnSubscribe(SubscribeUnSubscribe.newBuilder().setUsrName(username).setTopicName(topic).build());

        System.out.println("[SUCCESS] Subscrição cancelada com sucesso!");
    }

    /**
     * Difunde uma mensagem para os subscritores de um tópico.
     */
    private static void Publish() {
        System.out.print("Tópico de destino: ");
        String topic = scan.nextLine();

        System.out.print("Identificação do emissor: ");
        String username = scan.nextLine();

        System.out.print("Mensagem a difundir: ");
        String msgContent = scan.nextLine();

        System.out.print("Quer anexar ficheiro? (sim/nao): ");
        String fileAnexo = scan.nextLine();
        if (fileAnexo.toLowerCase().equals("sim")) {
            System.out.print("Nome do bucket: ");
            String bucket = scan.nextLine();
            System.out.print("Nome do blob: ");
            String blob = scan.nextLine();

            msgContent = msgContent + ";" + bucket + ";" + blob;
        }

        ForumMessage forumMsg = ForumMessage.newBuilder().setTopicName(topic).setFromUser(username).setTxtMsg(msgContent).build();

        // Invocação síncrona: confirmação de sucesso pelo servidor
        blockingStub.publishMessage(forumMsg);
        System.out.println("[SUCCESS] Conteúdo disseminado com sucesso para o tópico [" + topic + "].");
    }

    /**
     * Recupera a listagem exaustiva de tópicos ativos no servidor.
     */
    private static void listTopics() {
        System.out.println("[INFO] A solicitar inventário de tópicos ao servidor...");

        noBlockStub.getAllTopics(Empty.getDefaultInstance(), new StreamObserver<ExistingTopics>() {
            @Override
            public void onNext(ExistingTopics existingTopics) {
                System.out.println("\n--- TÓPICOS DISPONÍVEIS NO ECOSSISTEMA ---");
                if (existingTopics.getTopicNameList().isEmpty()) {
                    System.out.println(" (Nenhum tópico instanciado até ao momento) ");
                } else {
                    existingTopics.getTopicNameList().forEach(t -> System.out.println(" • " + t));
                }
                System.out.println("------------------------------------------");
            }

            @Override
            public void onError(Throwable t) {
                System.err.println("[ERROR] Falha na recuperação do inventário: " + t.getMessage());
            }

            @Override
            public void onCompleted() {
                System.out.print("Escolha uma opção: ");
            }
        });
    }

    /**
     * Interface Gráfica de Consola (CLI Menu).
     */
    private static int Menu() {
        int op;
        do {
            System.out.println("\n========= PAINEL DE CONTROLO FORUM =========");
            System.out.println("  1 | Subscrever Tópico (Receive Mode)      ");
            System.out.println("  2 | Cancelar Subscrição                   ");
            System.out.println("  3 | Publicar Conteúdo (Publish Mode)      ");
            System.out.println("  4 | Listar Inventário de Tópicos          ");
            System.out.println(" 99 | Encerrar Aplicação                    ");
            System.out.println("============================================");
            System.out.print("Selecione a operação pretendida: \n");
            try {
                op = Integer.parseInt(scan.nextLine());
            } catch (Exception e) {
                op = -1;
            }
        } while (!((op >= 1 && op <= 4) || op == 99));
        return op;
    }

    public static void downloadBlobFromBucket(String bucketNameMsg, String blobNameMsg) throws IOException {

        // Obter caminho da pasta do utilizador (ex: C:\Users\ruben)
        String userHome = System.getProperty("user.home");

        // Definir caminho para Downloads
        Path downloadTo = Paths.get(userHome, "Downloads", blobNameMsg);

        System.out.println("Download para: " + downloadTo);

        BlobId blobId = BlobId.of(bucketNameMsg, blobNameMsg);
        Blob blob = storage.get(blobId);

        if (blob == null) {
            System.out.println("No such Blob exists !");
            return;
        }

        // Garantir que a pasta existe
        Files.createDirectories(downloadTo.getParent());

        PrintStream writeTo = new PrintStream(Files.newOutputStream(downloadTo));

        if (blob.getSize() < 1_000_000) {
            // Blob pequeno → leitura direta
            byte[] content = blob.getContent();
            writeTo.write(content);
        } else {
            // Blob grande → leitura por chunks
            try (ReadChannel reader = blob.reader()) {
                WritableByteChannel channel = Channels.newChannel(writeTo);
                ByteBuffer bytes = ByteBuffer.allocate(64 * 1024);

                while (reader.read(bytes) > 0) {
                    bytes.flip();
                    channel.write(bytes);
                    bytes.clear();
                }
            }
        }

        writeTo.close();

        System.out.println("Blob " + blobNameMsg + " downloaded to " + downloadTo);
    }
}

