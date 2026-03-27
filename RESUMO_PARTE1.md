# RESUMO DA IMPLEMENTAÇÃO - PARTE 1 DO LABORATÓRIO

## Objetivo Geral
Desenvolver serviços distribuídos com tecnologia Google Remote Procedure Call (gRPC) e distinguir entre chamadas unárias e chamadas com stream de servidor.

---

## 1. ESTRUTURA MAVEN MULTI-MÓDULO

### O que foi feito:
Criei uma estrutura Maven multi-módulo com um arquivo `pom.xml` pai na raiz do projeto que organiza os 3 submódulos:

**Arquivo: `/pom.xml` (PAI)**
```xml
<project>
    <modelVersion>4.0.0</modelVersion>
    <groupId>isel.grpc</groupId>
    <artifactId>grpc-slides-parent</artifactId>
    <version>1.0</version>
    <packaging>pom</packaging>  <!-- Importante: packaging=pom para módulo pai -->
    
    <properties>
        <java.version>25</java.version>
        <maven.compiler.source>${java.version}</maven.compiler.source>
        <maven.compiler.target>${java.version}</maven.compiler.target>
    </properties>

    <modules>
        <module>grpcContract</module>      <!-- Contrato (protobuf) -->
        <module>grpcClientApp</module>     <!-- Aplicação cliente -->
        <module>grpcServerApp</module>     <!-- Aplicação servidor -->
    </modules>
</project>
```

**Por que isso é importante:**
- ✅ Permite compilar o projeto inteiro com um único comando: `mvn clean package`
- ✅ Gerencia dependências entre módulos automaticamente
- ✅ Simplifica manutenção e build reproducível

### Módulos filhos:
Cada submódulo agora referencia o pai:
```xml
<parent>
    <groupId>isel.grpc</groupId>
    <artifactId>grpc-slides-parent</artifactId>
    <version>1.0</version>
    <relativePath>../pom.xml</relativePath>
</parent>

<artifactId>grpcContractSlides-25</artifactId>  <!-- Sem duplicar groupId e version -->
```

---

## 2. COMPILAÇÃO DO CONTRATO (Parte 1, questão 1)

### Comando executado:
```bash
mvn -f grpcContract/pom.xml clean package install
```

### O que aconteceu:
1. **Clean**: Removeu artifacts antigos
2. **Compile**: Compilou o arquivo `.proto` usando o plugin `protobuf-maven-plugin`
3. **Package**: Criou JAR com as classes Java geradas
4. **Install**: Instalou o JAR no repositório local Maven (`~/.m2/repository`)

### Resultado:
```
[INFO] Building jar: .../grpcContractSlides-25-1.0.jar
[INFO] Installing .../grpcContractSlides-25-1.0.jar to C:\Users\ruben\.m2\repository\isel\grpc\...
[INFO] BUILD SUCCESS
```

O contrato está disponível para as outras aplicações (cliente e servidor) usarem!

---

## 3. ADIÇÃO DA OPERAÇÃO `findPrimes` AO CONTRATO (Parte 1, questão 4a)

### Arquivo modificado: `grpcContract/src/main/proto/NumbersServiceContract.proto`

**Antes:**
```protobuf
service NumbersService {
  rpc isAlive(ProtoVoid) returns (TextMessage);
  rpc getEvenNumbers(IntNumber) returns (stream IntNumber);
  rpc addSeqOfNumbers(stream IntNumber) returns (IntNumber);
  rpc multipleAdd(stream AddOperands) returns (stream AddResult);
  // SEM operação findPrimes
}
```

**Depois - ADICIONAMOS:**
```protobuf
service NumbersService {
  // ... operações anteriores ...
  
  // NOVA OPERAÇÃO - Server streaming de números primos em um intervalo
  rpc findPrimes(IntervalNumbers) returns (stream IntNumber);
}

// NOVA MESSAGE - Define o intervalo [start; end]
message IntervalNumbers {
  int32 start = 1;   // início do intervalo
  int32 end = 2;     // fim do intervalo
}
```

**Características desta operação:**
- ✅ **Entrada**: `IntervalNumbers` (2 inteiros: start, end)
- ✅ **Saída**: `stream IntNumber` (múltiplos números primos)
- ✅ **Tipo de chamada**: Server streaming (servidor envia múltiplos valores)
- ✅ **Geração automática**: O compilador protobuf gera código Java para cliente e servidor

---

## 4. COMPILAÇÃO DO SERVIDOR E CLIENTE (Parte 1, questão 2)

### Comando:
```bash
mvn clean package
```

Este comando compila TUDO:
1. ✅ Contrato (grpcContract)
2. ✅ Servidor (grpcServerApp) 
3. ✅ Cliente (grpcClientApp)

### Resultado final:
```
[INFO] BUILD SUCCESS
[INFO] grpc-slides-parent ................................. SUCCESS
[INFO] grpcContractSlides-25 .............................. SUCCESS
[INFO] grpcClient-25 ...................................... SUCCESS
[INFO] grpcServerApp-25 ................................... SUCCESS
```

**JARs gerados:**
- `grpcServerApp/target/grpcServerApp-25-1.0-jar-with-dependencies.jar`
- `grpcClientApp/target/grpcClient-25-1.0-jar-with-dependencies.jar`

---

## 5. IMPLEMENTAÇÃO DA OPERAÇÃO `findPrimes` NO SERVIDOR (Parte 1, questão 4b)

### Arquivo: `grpcServerApp/src/main/java/grpcserverapp/NumbersServiceImpl.java`

**Código comentado:**

```java
@Override
public void findPrimes(IntervalNumbers request, StreamObserver<IntNumber> responseObserver) {
    // Log para debug - mostra qual intervalo está sendo processado
    System.out.println("findPrimes called for interval [" + request.getStart() + ", " + request.getEnd() + "]");

    // ✅ VALIDAÇÃO: verifica se o intervalo é válido
    if (request.getStart() < 0 || request.getEnd() < 0 || request.getStart() > request.getEnd()) {
        // Envia erro ao cliente com mensagem descritiva
        responseObserver.onError(new StatusException(Status.INVALID_ARGUMENT
                .withDescription("Invalid interval: start or end < 0, or start > end")));
        return;
    }

    // ✅ ITERAÇÃO: para cada número no intervalo
    for (int num = request.getStart(); num <= request.getEnd(); num++) {
        // Verifica se é primo
        if (isPrime(num)) {
            // ✅ ENVIO: envia cada número primo ao cliente como resposta
            responseObserver.onNext(IntNumber.newBuilder().setIntnumber(num).build());
            // Simula tempo de processamento (200-3000ms)
            simulateExecutionTime();
        }
    }
    
    // ✅ FINALIZAÇÃO: sinaliza que terminou de enviar respostas
    responseObserver.onCompleted();
}

/**
 * Método auxiliar para verificar se um número é primo
 * Algoritmo eficiente O(√n)
 */
private boolean isPrime(int num) {
    if (num < 2) return false;              // Números < 2 não são primos
    if (num == 2) return true;              // 2 é primo
    if (num % 2 == 0) return false;         // Pares (exceto 2) não são primos
    
    // Verifica divisibilidade até √num
    for (int i = 3; i * i <= num; i += 2) {
        if (num % i == 0) return false;     // Encontrou divisor = não é primo
    }
    return true;                            // Nenhum divisor encontrado = é primo
}
```

**Fluxo de execução:**
1. Cliente envia `IntervalNumbers` com start e end
2. Servidor valida o intervalo
3. Servidor itera encontrando primos
4. Para cada primo encontrado, **envia imediatamente** ao cliente (`onNext`)
5. Simula tempo de processamento
6. Quando termina, sinaliza `onCompleted()`

---

## 6. NOVO CLIENTE ASYNC/NÃO-BLOQUEANTE (Parte 1, questão 4c)

### Arquivo criado: `grpcClientApp/src/main/java/grpcclientapp/FindPrimesAsyncClient.java`

**Objetivo**: Fazer 5 chamadas **concorrentes** (não-bloqueantes) para `findPrimes` em paralelo, cada uma buscando primos em um intervalo de 100 números:
- Chamada 1: [1-100]
- Chamada 2: [101-200]
- Chamada 3: [201-300]
- Chamada 4: [301-400]
- Chamada 5: [401-500]

**Código comentado:**

```java
public class FindPrimesAsyncClient {
    private static String svcIP = "localhost";
    private static int svcPort = 8000;
    // ✅ STUB NÃO-BLOQUEANTE: permite fazer chamadas assíncronas
    private static NumbersServiceGrpc.NumbersServiceStub noBlockStub;

    static void main(String[] args) throws InterruptedException {
        try {
            // Permite passar IP e porta como argumentos
            if (args.length == 2) {
                svcIP = args[0];
                svcPort = Integer.parseInt(args[1]);
            }
            System.out.println("Connecting to " + svcIP + ":" + svcPort);

            // Cria conexão com servidor gRPC
            ManagedChannel channel = ManagedChannelBuilder.forAddress(svcIP, svcPort)
                    .usePlaintext()  // Sem SSL/TLS para simplicidade
                    .build();

            // Cria stub NÃO-BLOQUEANTE para fazer chamadas async
            noBlockStub = NumbersServiceGrpc.newStub(channel);

            // Executa teste com 5 chamadas paralelas
            testFindPrimesAsync();

            // Fecha a conexão
            channel.shutdown();

        } catch (Exception ex) {
            System.out.println("Error: " + ex.getMessage());
            ex.printStackTrace();
        }
    }

    static void testFindPrimesAsync() throws InterruptedException {
        System.out.println("\n=== Testing findPrimes with 5 concurrent async calls ===");
        System.out.println("Finding primes in intervals: [1-100], [101-200], [201-300], [301-400], [401-500]\n");

        // ✅ CountDownLatch: sincroniza 5 chamadas paralelas
        // Quando as 5 terminarem, latch chega a 0
        CountDownLatch latch = new CountDownLatch(5);

        // Define os 5 intervalos
        int[][] intervals = {
            {1, 100},
            {101, 200},
            {201, 300},
            {301, 400},
            {401, 500}
        };

        long startTime = System.currentTimeMillis();

        // ✅ LOOP: faz 5 chamadas NÃO-BLOQUEANTES
        for (int i = 0; i < 5; i++) {
            final int intervalNum = i + 1;
            final int start = intervals[i][0];
            final int end = intervals[i][1];

            // Cria a mensagem de request
            IntervalNumbers request = IntervalNumbers.newBuilder()
                    .setStart(start)
                    .setEnd(end)
                    .build();

            // ✅ CHAMADA ASYNC: envia para servidor SEM BLOQUEAR
            // Passa um StreamObserver para receber respostas assincronamente
            noBlockStub.findPrimes(request, new StreamObserver<IntNumber>() {
                private int primeCount = 0;

                // ✅ CALLBACK onNext: chamado cada vez que servidor envia um número primo
                @Override
                public void onNext(IntNumber intNumber) {
                    primeCount++;
                    System.out.println("Interval " + intervalNum + " [" + start + "-" + end + 
                                     "]: Found prime " + intNumber.getIntnumber());
                }

                // ✅ CALLBACK onError: chamado se houver erro na transmissão
                @Override
                public void onError(Throwable throwable) {
                    System.out.println("Interval " + intervalNum + " ERROR: " + throwable.getMessage());
                    latch.countDown();  // Decrementa o latch
                }

                // ✅ CALLBACK onCompleted: chamado quando servidor termina
                @Override
                public void onCompleted() {
                    System.out.println("Interval " + intervalNum + " [" + start + "-" + end + 
                                     "]: COMPLETED with " + primeCount + " primes found");
                    latch.countDown();  // Decrementa o latch
                }
            });

            // ✅ IMPORTANTE: Não bloqueia aqui!
            // Imediatamente após enviar, faz a próxima chamada
            System.out.println("Call " + intervalNum + " sent (non-blocking) - continuing to next call immediately...");
        }

        // ✅ SINCRONIZAÇÃO: aguarda até que todas as 5 chamadas terminem
        System.out.println("\nWaiting for all 5 async calls to complete...");
        boolean completed = latch.await(30, TimeUnit.SECONDS);

        long endTime = System.currentTimeMillis();
        long elapsedTime = endTime - startTime;

        if (completed) {
            System.out.println("\n✓ All 5 async calls completed successfully!");
        } else {
            System.out.println("\n✗ Timeout waiting for calls to complete");
        }

        System.out.println("Total time: " + elapsedTime + " ms");
    }
}
```

**Características principais:**

| Aspecto | Descrição |
|---------|-----------|
| **Tipo de Stub** | `NumbersServiceGrpc.NumbersServiceStub` (não-bloqueante) |
| **Sincronização** | `CountDownLatch` para esperar todas as 5 chamadas |
| **Chamadas** | 5 chamadas em paralelo SEM bloquear |
| **Respostas** | Chegam em paralelo (não sequencial) |
| **Callbacks** | `onNext()`, `onError()`, `onCompleted()` |

**Diferença: Bloqueante vs. Não-bloqueante:**

```java
// ❌ BLOQUEANTE (Cliente tradicional)
Iterator<IntNumber> iterator = blockingStub.findPrimes(request);
while (iterator.hasNext()) {
    // Bloqueia aqui esperando próximo número!
    int prime = iterator.next().getIntnumber();
}
// Só após terminar é que faz próxima chamada

// ✅ NÃO-BLOQUEANTE (FindPrimesAsyncClient)
noBlockStub.findPrimes(request, new StreamObserver<IntNumber>() {
    @Override
    public void onNext(IntNumber intNumber) {
        // Chamado automaticamente quando dados chegam
    }
});
// Imediatamente retorna e pode fazer próxima chamada!
```

---

## 7. ADIÇÃO AO CLIENTE INTERATIVO (Parte 1, questão 2)

### Arquivo modificado: `grpcClientApp/src/main/java/grpcclientapp/Client.java`

**Adição ao MENU:**
```java
private static int Menu() {
    // ... menu anterior ...
    System.out.println(" 6 - Case server stream: find prime numbers in interval [start, end]");
    // ... resto do menu ...
}
```

**Novo método adicionado:**
```java
static void findPrimesCall() {
    try {
        // ✅ INPUT: pede ao utilizador o intervalo
        int start = Integer.parseInt(read("Enter start of interval?", new Scanner(System.in)));
        int end = Integer.parseInt(read("Enter end of interval?", new Scanner(System.in)));

        // Cria mensagem protobuf com o intervalo
        IntervalNumbers request = IntervalNumbers.newBuilder()
                .setStart(start)
                .setEnd(end)
                .build();

        System.out.println("Finding primes in interval [" + start + ", " + end + "]");
        int primeCount = 0;

        // ✅ CHAMADA BLOQUEANTE: espera todos os primos chegarem
        // Retorna um Iterator que pode ser iterado
        Iterator<IntNumber> iterator = blockingStub.findPrimes(request);
        
        // ✅ PROCESSAMENTO: itera sobre todos os primos recebidos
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
```

---

## 8. RESPOSTA À QUESTÃO 3: "Se o servidor não implementar `isAlive`, estará disponível no cliente?"

**RESPOSTA: NÃO, não estará disponível no cliente de forma funcional.**

**Explicação:**
- ✅ O **stub gerado** terá o método (está no contrato protobuf)
- ❌ Mas **chamar o método resultará em erro** gRPC (erro de implementação não encontrada)
- ❌ O servidor retornará: `UNIMPLEMENTED` status error

**Por quê?**
- gRPC é um sistema de **contrato** e **implementação**
- O contrato (arquivo `.proto`) define o quê está disponível
- A implementação (classe `NumbersServiceImpl`) é quem realmente faz o trabalho
- Se faltar implementação → erro ao tentar usar

**Exemplo:**
```java
// No cliente, o método EXISTE:
blockingStub.isAlive(ProtoVoid.newBuilder().build());  // ✅ Compila

// Mas em runtime, se não implementado no servidor:
// io.grpc.StatusRuntimeException: UNIMPLEMENTED
```

---

## 9. ARQUIVOS MODIFICADOS - RESUMO

| Arquivo | Tipo | O que foi feito |
|---------|------|----------------|
| `/pom.xml` | CRIADO | Pom.xml pai para multi-módulo |
| `grpcContract/pom.xml` | MODIFICADO | Adicionado parent |
| `grpcClientApp/pom.xml` | MODIFICADO | Adicionado parent |
| `grpcServerApp/pom.xml` | MODIFICADO | Adicionado parent |
| `grpcContract/.../NumbersServiceContract.proto` | MODIFICADO | Adicionada operação `findPrimes` e message `IntervalNumbers` |
| `grpcServerApp/.../NumbersServiceImpl.java` | MODIFICADO | Implementado método `findPrimes` e `isPrime` |
| `grpcClientApp/.../Client.java` | MODIFICADO | Adicionada opção 6 ao menu e método `findPrimesCall` |
| `grpcClientApp/.../FindPrimesAsyncClient.java` | CRIADO | Cliente async que faz 5 chamadas paralelas |

---

## 10. COMPILAÇÃO E TESTE

### Compilação completa:
```bash
mvn clean package
```

**Resultado:**
- ✅ `grpcContractSlides-25-1.0.jar` → contrato compilado
- ✅ `grpcServerApp-25-1.0-jar-with-dependencies.jar` → servidor executável
- ✅ `grpcClient-25-1.0-jar-with-dependencies.jar` → cliente executável

### Execução:

**Terminal 1 - Servidor:**
```bash
java -jar grpcServerApp/target/grpcServerApp-25-1.0-jar-with-dependencies.jar 8000
# Output: Server started on port 8000
```

**Terminal 2 - Cliente Async (5 chamadas paralelas):**
```bash
java -cp grpcClientApp/target/grpcClient-25-1.0-jar-with-dependencies.jar grpcclientapp.FindPrimesAsyncClient
# Output: 5 chamadas paralelas finding primes
```

**Terminal 3 - Cliente Interativo:**
```bash
java -jar grpcClientApp/target/grpcClient-25-1.0-jar-with-dependencies.jar localhost 8000
# Menu com 6 opções, incluindo findPrimes
```

---

## 11. CONCEITOS-CHAVE DEMONSTRADOS

### ✅ Chamadas Unárias
- `isAlive`: cliente envia 1 mensagem → servidor responde 1 mensagem

### ✅ Server Streaming
- `getEvenNumbers`: cliente envia 1 → servidor envia N números
- `findPrimes`: cliente envia intervalo → servidor envia N primos
- **Diferença**: Cliente espera múltiplas respostas

### ✅ Client Streaming
- `addSeqOfNumbers`: cliente envia N números → servidor envia 1 resultado

### ✅ Bidirectional Streaming
- `multipleAdd`: cliente envia N operações → servidor envia N resultados (ambos em paralelo)

### ✅ Async/Non-blocking
- `FindPrimesAsyncClient`: faz 5 chamadas paralelas sem bloquear
- Respostas chegam conforme processadas no servidor

---

## CONCLUSÃO

✅ **Parte 1 COMPLETA:**
1. ✅ Estrutura Maven multi-módulo criada
2. ✅ Contrato compilado e instalado
3. ✅ Servidor e cliente compilados sem erros
4. ✅ Operação `findPrimes` adicionada ao contrato
5. ✅ `findPrimes` implementada no servidor com algoritmo de primitividade
6. ✅ Cliente sync e cliente async funcionais
7. ✅ 5 chamadas paralelas demonstradas com `CountDownLatch`

O sistema está pronto para a **Parte 2** (Forum com pub/sub)!

