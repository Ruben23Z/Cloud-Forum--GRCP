package grpcforumserver;

import com.google.protobuf.Empty;
import forum.ExistingTopics;
import forum.ForumGrpc;
import forum.ForumMessage;
import forum.SubscribeUnSubscribe;
import io.grpc.stub.StreamObserver;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Implementação do serviço gRPC Forum.
 * Esta classe gere o estado do servidor, as subscrições e a disseminação de mensagens entre utilizadores.
 */
public class ForumServiceImpl extends ForumGrpc.ForumImplBase {

    /**
     * Repositório central de tópicos e subscritores.
     * Estrutura: { Nome_do_Tópico -> { Username -> StreamObserver_para_Notificações } }
     * Utiliza ConcurrentHashMap para garantir a consistência de dados em ambientes multi-thread (concorrência).
     */
    private final ConcurrentMap<String, ConcurrentMap<String, StreamObserver<ForumMessage>>> topicsMap = new ConcurrentHashMap<>();

    @Override
    /**
     * Operação: topicSubscribe
     * Descrição: Estabelece uma subscrição persistente a um tópico específico.
     * Caso o tópico não exista, este é instanciado automaticamente.
     */
    public void topicSubscribe(SubscribeUnSubscribe request, StreamObserver<ForumMessage> responseObserver) {
        String topic = request.getTopicName().trim();
        String username = request.getUsrName().trim();

        // Validação de inputs: evita strings vazias ou nulas
        if (topic.isEmpty() || username.isEmpty()) {
            responseObserver.onError(io.grpc.Status.INVALID_ARGUMENT
                    .withDescription("Erro: Nome do tópico e utilizador não podem estar vazios.")
                    .asRuntimeException());
            return;
        }

        System.out.println("[INFO] Nova tentativa de subscrição: Utilizador [" + username + "] no tópico [" + topic + "]");
// Verifica se o tópico já existe no mapa; se não, cria um novo mapa para utilizadores
        if (!(topicsMap.containsKey(topic))) {
            topicsMap.put(topic, new ConcurrentHashMap<>());
        }
        // Adiciona o utilizador e o seu StreamObserver ao mapa do tópico
        topicsMap.get(topic).put(username, responseObserver);

        System.out.println("[SUCCESS] Utilizador [" + username + "] subscrito com sucesso em [" + topic + "]");
        // Note: responseObserver.onCompleted() não é invocado para manter o stream de servidor aberto
    }

    @Override
    /**
     * Operação: publishMessage
     * Descrição: Difunde uma mensagem para todos os subscritores de um tópico, excluindo o emissor.
     * Requisito: O emissor deve estar previamente subscrito no tópico alvo.
     */
    public void publishMessage(ForumMessage request, StreamObserver<Empty> responseObserver) {
        String topic = request.getTopicName().trim();
        String sender = request.getFromUser().trim();

        System.out.println("[INFO] Publicação recebida de [" + sender + "] para o tópico [" + topic + "]");

        // Recupera o conjunto de subscritores do tópico selecionado
        ConcurrentMap<String, StreamObserver<ForumMessage>> subscribers = topicsMap.get(topic);

        // Validação de segurança: verifica se o tópico existe e se o remetente é um subscritor ativo
        if (subscribers == null || !subscribers.containsKey(sender)) {
            String errorMsg = "Ação negada: O utilizador [" + sender + "] não possui subscrição ativa no tópico [" + topic + "]";
            System.err.println("[WARNING] " + errorMsg);
            
            // Lançamento de erro com status específico de permissão (Forbidden/Permission Denied)
            responseObserver.onError(io.grpc.Status.PERMISSION_DENIED
                    .withDescription(errorMsg)
                    .asRuntimeException());
            return;
        }

        // Validação do conteúdo da mensagem
        if (request.getTxtMsg().trim().isEmpty()) {
            responseObserver.onError(io.grpc.Status.INVALID_ARGUMENT
                    .withDescription("Erro: Não é permitido publicar mensagens vazias.")
                    .asRuntimeException());
            return;
        }

        // Iteração sobre os subscritores para encaminhamento da mensagem (Broadcast seletivo)
        subscribers.forEach((user, observer) -> {
            if (!user.equals(sender)) {
                try {
                    observer.onNext(request);
                } catch (Exception e) {
                    // Tratamento de robustez: remove observadores que falharam (e.g., desconexão abrupta do cliente)
                    System.err.println("[CLEANUP] Falha ao notificar [" + user + "]. Removendo subscritor inativo.");
                    subscribers.remove(user); // remover a posteriori

                }
            }
        });

        // Resposta unária de confirmação (Ack)
        responseObserver.onNext(Empty.getDefaultInstance());
        responseObserver.onCompleted();
    }


    @Override
    /**
     * Operação: topicUnSubscribe
     * Descrição: Finaliza a subscrição de um utilizador a um tópico, removendo-o da estrutura de memória.
     */
    public void topicUnSubscribe(SubscribeUnSubscribe request, StreamObserver<Empty> responseObserver) {
        String topic = request.getTopicName().trim();
        String username = request.getUsrName().trim();

        System.out.println("[INFO] Pedido de cancelamento de subscrição: [" + username + "] em [" + topic + "]");

        // Remoção segura do utilizador do mapa correspondente ao tópico
        ConcurrentMap<String, StreamObserver<ForumMessage>> subscribers = topicsMap.get(topic);
        if (subscribers != null) {
            StreamObserver<ForumMessage> removedObserver = subscribers.remove(username);
            if (removedObserver != null) {
                removedObserver.onCompleted();
                System.out.println("[SUCCESS] Utilizador [" + username + "] removido do tópico [" + topic + "] e stream encerrada.");
            } else {
                System.out.println("[WARNING] Utilizador [" + username + "] não encontrado no tópico [" + topic + "].");
            }
        }

        responseObserver.onNext(Empty.getDefaultInstance());
        responseObserver.onCompleted();
    }

    @Override
    /**
     * Operação: getAllTopics
     * Descrição: Providencia uma listagem exaustiva de todos os tópicos instanciados no servidor.
     */
    public void getAllTopics(Empty request, StreamObserver<ExistingTopics> responseObserver) {
        System.out.println("[INFO] Invocada listagem global de tópicos.");
        
        ExistingTopics.Builder builder = ExistingTopics.newBuilder();
        
        // Agregação dos identificadores de tópicos presentes no mapa de estado
        topicsMap.keySet().forEach(builder::addTopicName);

        ExistingTopics result = builder.build();
        System.out.println("[INFO] Retornados " + result.getTopicNameCount() + " tópicos disponíveis.");

        responseObserver.onNext(result);
        responseObserver.onCompleted();
    }
}
