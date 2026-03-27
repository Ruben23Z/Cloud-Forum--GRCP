package grpcclientapp;

/**
 * EvenNumbersStream é um StreamObserver usado para receber uma stream de IntNumber
 * enviada pelo servidor no método getEvenNumbers.
 *
 * Comentários explicam cada método e a lógica interna.
 */

import io.grpc.stub.StreamObserver;
import servicestubs.IntNumber;

public class EvenNumbersStream implements StreamObserver<IntNumber> {
    // variável que indica se a stream foi concluída
    boolean completed=false;

    // onNext: chamado sempre que o servidor envia um IntNumber
    @Override
    public void onNext(IntNumber reply) {
        // Imprime o número par recebido
        System.out.println("Another even number: " + reply.getIntnumber());
    }

    // onError: chamado se ocorrer um erro no stream
    @Override
    public void onError(Throwable throwable) {
        // Imprime mensagem de erro e marca como concluída para o cliente parar de aguardar
        System.out.println("Completed with error: "  +throwable.getMessage());
        completed=true;
    }

    // onCompleted: chamado quando o servidor termina de enviar todas as mensagens
    @Override
    public void onCompleted() {
        // Indica que terminou e marca o estado como concluído
        System.out.println("Even numbers completed");
        completed=true;
    }

    // isCompleted: método auxiliar para que o cliente verifique o estado da stream
    public boolean isCompleted() {
        return completed;
    }
}
