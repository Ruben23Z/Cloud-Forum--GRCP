package grpcforumserver;

import com.google.protobuf.Empty;
import forum.ExistingTopics;
import forum.ForumGrpc;
import forum.ForumMessage;
import forum.SubscribeUnSubscribe;
import io.grpc.stub.StreamObserver;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class ForumServiceImpl extends ForumGrpc.ForumImplBase {    // Placeholder implementation for now.

    // Estado: mapa topic -> (username -> StreamObserver)
    // Estrutura de dados para gerir tópicos e utilizadores subscritos
    private ConcurrentMap<String, ConcurrentMap<String, StreamObserver<ForumMessage>>> topicsMap = new ConcurrentHashMap<>();

    @Override
    // Método para subscrever um tópico: adiciona o utilizador ao mapa do tópico
    public void topicSubscribe(SubscribeUnSubscribe request, StreamObserver<ForumMessage> responseObserver) {
        // Obtém o nome do tópico do pedido
        String topico = request.getTopicName();
        // Obtém o nome do utilizador do pedido
        String username = request.getUsrName();

        // Verifica se o tópico já existe no mapa; se não, cria um novo mapa para utilizadores
        if (!(topicsMap.containsKey(topico))) {
            topicsMap.put(topico, new ConcurrentHashMap<>());
        }
        // Adiciona o utilizador e o seu StreamObserver ao mapa do tópico
        topicsMap.get(topico).put(username, responseObserver);
    }

    @Override
    // Método para publicar uma mensagem num tópico
    public void publishMessage(ForumMessage request, StreamObserver<Empty> responseObserver) {
        String topico = request.getTopicName();
        String username = request.getFromUser();

        // Obtém o mapa de utilizadores para o tópico
        ConcurrentMap<String, StreamObserver<ForumMessage>> users = topicsMap.get(topico);
        // Verifica se o tópico existe e se o utilizador está subscrito
        if (users == null || !users.containsKey(username)) {
            // Se não estiver subscrito, envia erro
            responseObserver.onError(new RuntimeException("User not subscribed to topic"));
            return;
        }
        // Envia a mensagem para todos os outros utilizadores subscritos no tópico
        for (String user : users.keySet()) {
            if (!user.equals(username)) {
                users.get(user).onNext(request);
            }
        }
        // Confirma o envio com Empty
        responseObserver.onNext(Empty.getDefaultInstance());
        responseObserver.onCompleted();
    }

    @Override
    // Método para cancelar subscrição de um tópico
    public void topicUnSubscribe(SubscribeUnSubscribe request, StreamObserver<Empty> responseObserver) {
        // Obtém o nome do tópico
        String topico = request.getTopicName();
        // Obtém o nome do utilizador
        String username = request.getUsrName();

        // Se o tópico existir, remove o utilizador do mapa
        if (topicsMap.containsKey(topico)) {
            topicsMap.get(topico).remove(username);
        }
        // Responde com Empty
        responseObserver.onNext(Empty.getDefaultInstance());
        responseObserver.onCompleted();
    }

    @Override
    // Método para obter todos os tópicos existentes
    public void getAllTopics(Empty request, StreamObserver<ExistingTopics> responseObserver) {
        // Cria um builder para ExistingTopics
        ExistingTopics.Builder builder = ExistingTopics.newBuilder();

        // Adiciona todos os nomes de tópicos ao builder
        for (String topic : topicsMap.keySet()) {
            builder.addTopicName(topic);
        }
        // Envia a resposta
        responseObserver.onNext(builder.build());
        responseObserver.onCompleted();
    }
}
