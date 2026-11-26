# VovóGuard — Guia completo de desenvolvimento

> App Android para bloquear chamadas de spam automaticamente, com foco em acessibilidade e simplicidade para usuários com baixa visão e pouca familiaridade com tecnologia.

---

## Índice

1. [Visão geral do projeto](#1-visão-geral-do-projeto)
2. [Conceitos fundamentais que você vai aprender](#2-conceitos-fundamentais-que-você-vai-aprender)
3. [Configuração do ambiente](#3-configuração-do-ambiente)
4. [Estrutura do projeto](#4-estrutura-do-projeto)
5. [Fase 1 — Núcleo de interceptação de chamadas](#5-fase-1--núcleo-de-interceptação-de-chamadas)
6. [Fase 2 — Banco de dados e histórico](#6-fase-2--banco-de-dados-e-histórico)
7. [Fase 3 — Sistema de score e bloqueio automático](#7-fase-3--sistema-de-score-e-bloqueio-automático)
8. [Fase 4 — Interface acessível](#8-fase-4--interface-acessível)
9. [Fase 5 — Onboarding e permissões](#9-fase-5--onboarding-e-permissões)
10. [Testes](#10-testes)
11. [Publicação e manutenção](#11-publicação-e-manutenção)
12. [Referências e leituras complementares](#12-referências-e-leituras-complementares)

---

## 1. Visão geral do projeto

### O problema

Apps gratuitos de bloqueio de spam resolvem um problema criando outro: são cheios de anúncios intrusivos, pedem permissões desnecessárias e têm interfaces complexas. Para alguém com baixa visão e pouca familiaridade com tecnologia, isso é inaceitável.

### A solução

Um app minimalista, sem anúncios, sem rastreamento, que:

- Funciona silenciosamente em background
- Usa apenas APIs nativas do Android (sem dependências externas)
- Tem interface de emergência extremamente simples (fonte grande, alto contraste)
- É configurado uma vez por você e esquecido pela sua avó

### Princípios de design

**KISS (Keep It Simple, Stupid):** cada decisão técnica deve ser avaliada pela pergunta "isso facilita a vida da minha avó?". Se não, corta.

**Zero interação necessária:** o app funciona sem que ela abra. A interface existe para você monitorar remotamente, não para ela usar.

**Privacidade por padrão:** nenhum dado sai do aparelho. Tudo é processado e armazenado localmente.

### Fluxo de funcionamento

```
Chamada recebida pelo Android
         │
         ▼
 CallScreeningService intercepta
         │
    ┌────┴────┐
    │         │
  Na agenda?  Não
    │         │
   Toca    Na blacklist?
            │         │
           Sim        Não
            │         │
         Rejeita   Score >= 60?
                    │        │
                   Sim       Não
                    │         │
               Rejeita    Silencia
               + blacklist + registra
                           + incrementa score
```

---

## 2. Conceitos fundamentais que você vai aprender

Antes de escrever código, é importante entender o que o Android oferece nativamente para esse tipo de funcionalidade.

### 2.1 CallScreeningService

É o coração do projeto. Introduzido no Android 10 (API 29), permite que um app intercepte chamadas **antes** de elas tocarem no aparelho.

**Como funciona:** O Android chama seu serviço para cada chamada recebida. Você tem alguns segundos para responder com uma `CallResponse`, que pode:
- Deixar a chamada passar normalmente
- Silenciar a chamada (não toca, mas aparece na tela)
- Rejeitar a chamada completamente
- Rejeitar e enviar para caixa postal

**Por que é melhor que alternativas antigas:** Antes do Android 10, apps precisavam de gambiarras como usar `TelecomManager` com permissões de sistema ou interceptar broadcasts. O `CallScreeningService` é a forma oficial, segura e estável.

**Limitação importante:** Apenas **um** app pode ser o serviço de filtragem de chamadas ativo por vez. O usuário precisa escolher seu app nas configurações do sistema. Você vai cuidar disso no onboarding.

### 2.2 ContactsProvider

O Android expõe a agenda de contatos através de um `ContentProvider`, acessível via `ContentResolver`. Você não lê um arquivo — você faz queries como se fosse um banco de dados.

```
ContentResolver → ContactsContract.CommonDataKinds.Phone → cursor com números
```

### 2.3 Room (SQLite)

Room é a biblioteca oficial do Android para banco de dados SQLite. Ela tem três componentes:

- **Entity:** uma data class Kotlin anotada que vira uma tabela
- **DAO (Data Access Object):** interface com as queries em anotações
- **Database:** a classe que junta tudo e fornece instância do banco

Room compila suas queries em tempo de build, então erros de SQL aparecem antes de rodar o app — uma vantagem enorme.

### 2.4 WorkManager

Para tarefas em background que precisam ser confiáveis (rodar mesmo se o app for fechado, mesmo após reboot), o Android recomenda WorkManager. Você vai usar para a tarefa periódica de análise de padrões suspeitos.

**Não confunda com:** `AsyncCoroutine` (para operações únicas e rápidas), `Service` (para operações longas em foreground), `AlarmManager` (para alarmes precisos — exagero para nosso caso).

### 2.5 Jetpack Compose

A toolkit moderna de UI do Android. Em vez de inflar XMLs de layout, você descreve a interface como funções `@Composable`. É declarativo: você descreve o **estado** e o Compose renderiza.

---

## 3. Configuração do ambiente

### 3.1 Android Studio

Baixe a versão mais recente em: https://developer.android.com/studio

Durante a instalação, o Android Studio instala automaticamente:
- JDK (Java Development Kit)
- Android SDK
- Emulador Android

### 3.2 Criando o projeto

1. Abra o Android Studio
2. **New Project → Empty Activity**
3. Configure:

| Campo | Valor |
|---|---|
| Name | VovóGuard |
| Package name | `com.seunome.vovoguard` |
| Save location | onde preferir |
| Language | **Kotlin** |
| Minimum SDK | **API 29 (Android 10)** |
| Build configuration | Kotlin DSL |

> **Por que API 29 mínimo?** O `CallScreeningService` com capacidade de rejeitar chamadas exige API 29. Definir isso como mínimo garante que todas as APIs que você vai usar estão disponíveis — sem if/else de versão.

4. Clique em **Finish** e aguarde o Gradle sincronizar.

### 3.3 Configurando o `build.gradle.kts`

Abra o arquivo `app/build.gradle.kts` e configure as dependências:

```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    // Adicione o plugin do KSP (Kotlin Symbol Processing) para o Room:
    id("com.google.devtools.ksp") version "2.0.21-1.0.27"
}

android {
    namespace = "com.seuname.vovoguard"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.seuname.vovoguard"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    // Core Android
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    // Room (banco de dados)
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // ViewModel + Coroutines
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Testes
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
```

Após editar, clique em **Sync Now** na barra amarela que aparece.

### 3.4 Permissões no AndroidManifest.xml

Abra `app/src/main/AndroidManifest.xml`. Adicione as permissões **antes** da tag `<application>`:

```xml
<!-- Leitura de contatos para a whitelist -->
<uses-permission android:name="android.permission.READ_CONTACTS" />

<!-- Leitura do log de chamadas para histórico -->
<uses-permission android:name="android.permission.READ_CALL_LOG" />

<!-- Estado do telefone (necessário para CallScreeningService) -->
<uses-permission android:name="android.permission.READ_PHONE_STATE" />

<!-- Para atender/rejeitar chamadas programaticamente -->
<uses-permission android:name="android.permission.ANSWER_PHONE_CALLS" />

<!-- Para inicializar o WorkManager após reboot -->
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

<!-- Para o WorkManager rodar em background -->
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
```

---

## 4. Estrutura do projeto

Organizar bem desde o início evita refatorações dolorosas. Use a seguinte estrutura de pacotes:

```
com.seuname.vovoguard/
├── data/
│   ├── db/
│   │   ├── AppDatabase.kt          ← instância do Room
│   │   ├── CallRecord.kt           ← Entity: registro de chamada
│   │   ├── BlockedNumber.kt        ← Entity: número bloqueado
│   │   └── CallRecordDao.kt        ← DAO com as queries
│   └── repository/
│       └── CallRepository.kt       ← abstração entre DAO e lógica
├── domain/
│   └── scoring/
│       └── SpamScorer.kt           ← lógica de score de suspeita
├── service/
│   └── VovoCallScreeningService.kt ← o coração do app
├── worker/
│   └── SuspectAnalysisWorker.kt    ← análise periódica em background
├── ui/
│   ├── theme/
│   │   ├── Color.kt
│   │   ├── Theme.kt
│   │   └── Type.kt                 ← tipografia com fonte grande
│   ├── screen/
│   │   ├── HomeScreen.kt           ← tela principal
│   │   └── BlockedListScreen.kt    ← lista de bloqueados
│   └── viewmodel/
│       └── HomeViewModel.kt
└── MainActivity.kt
```

> **Dica de aprendizado:** Essa divisão segue uma arquitetura chamada **Clean Architecture** adaptada para Android. A ideia central é separar responsabilidades: `data` cuida de persistência, `domain` cuida de regras de negócio, `service` cuida de integrações com o sistema, `ui` cuida de apresentação. Cada camada só conhece a camada abaixo dela.

---

## 5. Fase 1 — Núcleo de interceptação de chamadas

Esta é a fase mais importante. Sem ela, o app não faz nada. Implemente e teste antes de avançar.

### 5.1 Declarando o serviço no AndroidManifest.xml

Dentro da tag `<application>`, adicione:

```xml
<service
    android:name=".service.VovoCallScreeningService"
    android:permission="android.permission.BIND_SCREENING_SERVICE"
    android:exported="true">
    <intent-filter>
        <action android:name="android.telecom.CallScreeningService" />
    </intent-filter>
</service>
```

**Por que `exported="true"`?** O sistema Android precisa conseguir "ligar" para o seu serviço externamente. Sem isso, o `CallScreeningService` nunca será chamado.

**Por que `android:permission="BIND_SCREENING_SERVICE"`?** Garante que apenas o sistema Android (e não outros apps) pode se conectar ao seu serviço.

### 5.2 Criando o CallScreeningService

Crie o arquivo `service/VovoCallScreeningService.kt`:

```kotlin
package com.seuname.vovoguard.service

import android.telecom.Call
import android.telecom.CallScreeningService
import com.seuname.vovoguard.data.repository.CallRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class VovoCallScreeningService : CallScreeningService() {

    // Criamos um escopo de coroutine associado ao ciclo de vida do serviço.
    // SupervisorJob: se uma coroutine filha falhar, não cancela as outras.
    // Dispatchers.IO: thread pool otimizada para operações de I/O (banco, rede).
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    private lateinit var repository: CallRepository

    override fun onCreate() {
        super.onCreate()
        // Inicializamos o repository aqui (não no construtor) porque o
        // contexto (applicationContext) só está disponível após onCreate().
        repository = CallRepository(applicationContext)
    }

    // Este método é chamado pelo Android para cada chamada recebida.
    // Você DEVE chamar respondToCall() dentro dele, ou a chamada trava.
    override fun onScreenCall(callDetails: Call.Details) {
        val phoneNumber = callDetails.handle?.schemeSpecificPart ?: run {
            // Número indisponível (chamada bloqueada/privada) — rejeita sempre
            respondToCall(callDetails, buildRejectResponse())
            return
        }

        // Usamos coroutine porque as consultas ao banco são assíncronas.
        // O Android nos dá uma janela de tempo para responder — coroutines
        // garantem que não bloqueamos a thread principal.
        serviceScope.launch {
            val decision = repository.evaluateCall(phoneNumber)
            respondToCall(callDetails, buildResponse(decision))

            // Registra a chamada no histórico, independente da decisão
            repository.recordCall(phoneNumber, decision)
        }
    }

    // Constrói a resposta correta baseada na decisão do repository
    private fun buildResponse(decision: CallDecision): CallResponse {
        return when (decision) {
            CallDecision.ALLOW -> CallResponse.Builder()
                .setDisallowCall(false)
                .build()

            CallDecision.SILENCE -> CallResponse.Builder()
                .setDisallowCall(false)
                .setSilenceCall(true) // Não toca, mas aparece na tela
                .build()

            CallDecision.REJECT -> buildRejectResponse()
        }
    }

    private fun buildRejectResponse(): CallResponse {
        return CallResponse.Builder()
            .setDisallowCall(true)        // Rejeita a chamada
            .setRejectCall(true)          // Envia sinal de ocupado para o chamador
            .setSkipCallLog(false)        // Mantém no log (para auditoria)
            .setSkipNotification(true)    // Não mostra notificação
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Cancelamos o job para não vazar recursos quando o serviço for destruído
        serviceJob.cancel()
    }
}

// Enum simples para representar as três possíveis decisões
enum class CallDecision {
    ALLOW,    // Número na agenda → deixa passar
    SILENCE,  // Desconhecido mas com score baixo → silencia e registra
    REJECT    // Na blacklist ou score alto → rejeita imediatamente
}
```

> **Dica de aprendizado — Coroutines:** Coroutines são a forma idiomática de fazer código assíncrono em Kotlin. `launch { }` cria uma coroutine que roda em paralelo sem bloquear. `Dispatchers.IO` diz "rode isso numa thread de I/O". Isso é importante porque consultas ao banco de dados não podem rodar na main thread (causaria `NetworkOnMainThreadException` equivalente).

### 5.3 Lendo contatos da agenda

Crie o arquivo `data/repository/ContactsHelper.kt`:

```kotlin
package com.seuname.vovoguard.data.repository

import android.content.Context
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ContactsHelper {

    // Normaliza um número de telefone removendo formatação.
    // "+55 (11) 91234-5678" vira "5511912345678"
    fun normalizeNumber(number: String): String {
        return number.filter { it.isDigit() }
    }

    // Retorna true se o número estiver na agenda de contatos.
    // Usamos withContext(Dispatchers.IO) para garantir que a query
    // ao ContentProvider não rode na main thread.
    suspend fun isInContacts(context: Context, phoneNumber: String): Boolean {
        return withContext(Dispatchers.IO) {
            val normalizedInput = normalizeNumber(phoneNumber)

            // ContentResolver é a forma de acessar dados de outros apps
            // (como a agenda) de forma segura no Android
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, // sem filtro WHERE — buscamos todos e comparamos localmente
                null,
                null
            )

            cursor?.use { c ->
                val numberIndex = c.getColumnIndex(
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                )
                while (c.moveToNext()) {
                    val contactNumber = c.getString(numberIndex) ?: continue
                    val normalizedContact = normalizeNumber(contactNumber)

                    // Comparação por sufixo: "11912345678" bate com
                    // "5511912345678" e vice-versa
                    if (normalizedInput.endsWith(normalizedContact) ||
                        normalizedContact.endsWith(normalizedInput)) {
                        return@withContext true
                    }
                }
                false
            } ?: false
        }
    }
}
```

> **Por que comparar por sufixo?** Números podem ter ou não o código do país (+55). "11912345678" e "5511912345678" são o mesmo número. Comparar se um termina com o outro cobre a maioria dos casos sem precisar de biblioteca de normalização.

---

## 6. Fase 2 — Banco de dados e histórico

### 6.1 Criando as Entities do Room

**`data/db/CallRecord.kt`** — representa uma chamada recebida:

```kotlin
package com.seuname.vovoguard.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "call_records")
data class CallRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val phoneNumber: String,

    // Timestamp em milissegundos (System.currentTimeMillis())
    // Armazenar como Long é mais eficiente que String
    val timestamp: Long,

    // "ALLOWED", "SILENCED", "REJECTED"
    val decision: String,

    // Score de suspeita no momento da chamada (0-100)
    val suspicionScore: Int
)
```

**`data/db/BlockedNumber.kt`** — lista de números bloqueados:

```kotlin
package com.seuname.vovoguard.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_numbers")
data class BlockedNumber(
    @PrimaryKey
    val phoneNumber: String, // Já normalizado (só dígitos)

    val blockedAt: Long = System.currentTimeMillis(),

    // "MANUAL" (você bloqueou) ou "AUTO" (sistema bloqueou por score)
    val reason: String,

    // Quantas chamadas esse número fez antes de ser bloqueado
    val callCount: Int = 0
)
```

### 6.2 Criando o DAO

**`data/db/CallRecordDao.kt`**:

```kotlin
package com.seuname.vovoguard.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface CallRecordDao {

    // Flow: ao invés de retornar uma lista uma vez, retorna um "stream"
    // que emite novos valores sempre que os dados mudam.
    // Perfeito para atualizar a UI automaticamente.
    @Query("SELECT * FROM call_records ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentCalls(): Flow<List<CallRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCall(record: CallRecord)

    // Conta quantas vezes um número específico ligou nos últimos N dias
    @Query("""
        SELECT COUNT(*) FROM call_records 
        WHERE phoneNumber = :number 
        AND timestamp > :since
    """)
    suspend fun countCallsSince(number: String, since: Long): Int

    // Retorna os horários das chamadas de um número (para detectar padrões)
    @Query("""
        SELECT timestamp FROM call_records 
        WHERE phoneNumber = :number 
        ORDER BY timestamp DESC 
        LIMIT 50
    """)
    suspend fun getCallTimestamps(number: String): List<Long>

    // Para a UI: total de chamadas bloqueadas no mês atual
    @Query("""
        SELECT COUNT(*) FROM call_records 
        WHERE decision IN ('SILENCED', 'REJECTED') 
        AND timestamp > :startOfMonth
    """)
    fun observeBlockedThisMonth(startOfMonth: Long): Flow<Int>
}
```

**`data/db/BlockedNumberDao.kt`**:

```kotlin
package com.seuname.vovoguard.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedNumberDao {

    @Query("SELECT * FROM blocked_numbers ORDER BY blockedAt DESC")
    fun observeAllBlocked(): Flow<List<BlockedNumber>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun blockNumber(blocked: BlockedNumber)

    @Delete
    suspend fun unblockNumber(blocked: BlockedNumber)

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_numbers WHERE phoneNumber = :number)")
    suspend fun isBlocked(number: String): Boolean

    @Query("SELECT COUNT(*) FROM blocked_numbers")
    fun observeTotalBlocked(): Flow<Int>
}
```

### 6.3 Criando o Database

**`data/db/AppDatabase.kt`**:

```kotlin
package com.seuname.vovoguard.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [CallRecord::class, BlockedNumber::class],
    version = 1,
    exportSchema = false // Em produção, considere exportar para migrações
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun callRecordDao(): CallRecordDao
    abstract fun blockedNumberDao(): BlockedNumberDao

    companion object {
        // @Volatile: garante que a variável é sempre lida da memória principal,
        // não de cache de thread. Essencial para Singleton em ambiente multi-thread.
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Padrão Singleton: uma única instância do banco para todo o app.
        // Múltiplas instâncias de Room podem causar inconsistências.
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "vovoguard.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
```

---

## 7. Fase 3 — Sistema de score e bloqueio automático

### 7.1 O algoritmo de score

**`domain/scoring/SpamScorer.kt`**:

```kotlin
package com.seuname.vovoguard.domain.scoring

import com.seuname.vovoguard.data.db.CallRecordDao
import java.util.Calendar

class SpamScorer(private val dao: CallRecordDao) {

    companion object {
        const val THRESHOLD_AUTO_BLOCK = 60  // Score para bloqueio automático
        const val THRESHOLD_SILENCE = 10     // Score mínimo para silenciar

        // Prefixos de telemarketing comuns no Brasil
        val TELEMARKETING_PREFIXES = listOf("0800", "0300", "4001", "4003", "4004")

        // DDDs com alto índice de spam reportado (pode ajustar)
        val HIGH_SPAM_DDDS = listOf("61", "71", "81")
    }

    // Calcula o score de suspeita de um número (0 a 100+).
    // Quanto maior, mais suspeito.
    suspend fun calculateScore(phoneNumber: String): Int {
        var score = 0
        val normalizedNumber = phoneNumber.filter { it.isDigit() }

        // Regra 1: prefixo de telemarketing (+30 pontos)
        if (TELEMARKETING_PREFIXES.any { normalizedNumber.startsWith(it) }) {
            score += 30
        }

        // Regra 2: DDD de alto índice de spam (+15 pontos)
        // Pega os dois dígitos após o código do país (55)
        val ddd = when {
            normalizedNumber.startsWith("55") -> normalizedNumber.substring(2, 4)
            normalizedNumber.length >= 2 -> normalizedNumber.substring(0, 2)
            else -> ""
        }
        if (ddd in HIGH_SPAM_DDDS) {
            score += 15
        }

        // Regra 3: frequência de chamadas nos últimos 7 dias
        val sevenDaysAgo = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L)
        val callCount = dao.countCallsSince(normalizedNumber, sevenDaysAgo)
        score += when {
            callCount >= 10 -> 40  // Muito insistente
            callCount >= 5  -> 25
            callCount >= 3  -> 15
            callCount >= 1  -> 10
            else            -> 0
        }

        // Regra 4: horário suspeito
        // (mais de 3 chamadas fora do horário comercial na última semana)
        val timestamps = dao.getCallTimestamps(normalizedNumber)
        val afterHoursCalls = timestamps.count { timestamp ->
            val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            hour < 8 || hour > 20
        }
        if (afterHoursCalls >= 3) {
            score += 20
        }

        // Regra 5: múltiplas chamadas no mesmo dia (+10 por dia com 3+ chamadas)
        val callsPerDay = timestamps
            .groupBy { timestamp ->
                Calendar.getInstance().apply { timeInMillis = timestamp }
                    .get(Calendar.DAY_OF_YEAR)
            }
            .values
            .count { it.size >= 3 }
        score += callsPerDay * 10

        return score
    }
}
```

> **Dica de aprendizado:** Esse sistema de score é um exemplo básico de **regras heurísticas**. Você pode refiná-lo com o tempo — adicionar novos padrões que observar, ajustar os pesos. Em sistemas mais sofisticados, isso evoluiria para machine learning, mas heurísticas são mais transparentes e fáceis de debugar.

### 7.2 Repository — juntando tudo

**`data/repository/CallRepository.kt`**:

```kotlin
package com.seuname.vovoguard.data.repository

import android.content.Context
import com.seuname.vovoguard.data.db.*
import com.seuname.vovoguard.domain.scoring.SpamScorer
import com.seuname.vovoguard.service.CallDecision
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class CallRepository(private val context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val callDao = db.callRecordDao()
    private val blockedDao = db.blockedNumberDao()
    private val scorer = SpamScorer(callDao)

    // Método central: avalia uma chamada e retorna a decisão
    suspend fun evaluateCall(rawNumber: String): CallDecision {
        val number = ContactsHelper.normalizeNumber(rawNumber)

        // 1ª verificação: está na agenda? → permite sempre
        if (ContactsHelper.isInContacts(context, number)) {
            return CallDecision.ALLOW
        }

        // 2ª verificação: está na blacklist? → rejeita sempre
        if (blockedDao.isBlocked(number)) {
            return CallDecision.REJECT
        }

        // 3ª verificação: calcula score de suspeita
        val score = scorer.calculateScore(number)

        return when {
            score >= SpamScorer.THRESHOLD_AUTO_BLOCK -> {
                // Bloqueia automaticamente e adiciona à blacklist
                blockedDao.blockNumber(
                    BlockedNumber(
                        phoneNumber = number,
                        reason = "AUTO",
                        callCount = callDao.countCallsSince(
                            number,
                            System.currentTimeMillis() - (30 * 24 * 60 * 60 * 1000L)
                        )
                    )
                )
                CallDecision.REJECT
            }
            score >= SpamScorer.THRESHOLD_SILENCE -> CallDecision.SILENCE
            else -> CallDecision.SILENCE // Desconhecidos sempre silenciados por padrão
        }
    }

    // Registra a chamada no histórico
    suspend fun recordCall(rawNumber: String, decision: CallDecision) {
        val number = ContactsHelper.normalizeNumber(rawNumber)
        val score = scorer.calculateScore(number)

        callDao.insertCall(
            CallRecord(
                phoneNumber = number,
                timestamp = System.currentTimeMillis(),
                decision = decision.name,
                suspicionScore = score
            )
        )
    }

    // Flows para a UI observar
    fun observeBlockedNumbers(): Flow<List<BlockedNumber>> =
        blockedDao.observeAllBlocked()

    fun observeBlockedThisMonth(): Flow<Int> {
        val startOfMonth = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }.timeInMillis
        return callDao.observeBlockedThisMonth(startOfMonth)
    }

    // Permite desbloquear um número manualmente
    suspend fun unblockNumber(blocked: BlockedNumber) {
        blockedDao.unblockNumber(blocked)
    }

    // Permite bloquear um número manualmente
    suspend fun blockNumber(number: String) {
        blockedDao.blockNumber(
            BlockedNumber(
                phoneNumber = ContactsHelper.normalizeNumber(number),
                reason = "MANUAL"
            )
        )
    }
}
```

### 7.3 Worker de análise periódica

Este worker roda periodicamente para analisar números que ainda não foram bloqueados mas acumularam score alto com o tempo.

**`worker/SuspectAnalysisWorker.kt`**:

```kotlin
package com.seuname.vovoguard.worker

import android.content.Context
import androidx.work.*
import com.seuname.vovoguard.data.db.AppDatabase
import com.seuname.vovoguard.data.db.BlockedNumber
import com.seuname.vovoguard.data.repository.ContactsHelper
import com.seuname.vovoguard.domain.scoring.SpamScorer
import java.util.concurrent.TimeUnit

class SuspectAnalysisWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getInstance(applicationContext)
        val callDao = db.callRecordDao()
        val blockedDao = db.blockedNumberDao()
        val scorer = SpamScorer(callDao)

        // Busca números distintos que ligaram nos últimos 30 dias
        // e ainda não estão na blacklist
        // (Você precisará adicionar essa query ao DAO)
        // ...análise e bloqueio automático...

        return Result.success()
    }

    companion object {
        // Registra o worker para rodar a cada 6 horas
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SuspectAnalysisWorker>(
                6, TimeUnit.HOURS
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiresBatteryNotLow(true) // Não roda com bateria baixa
                        .build()
                )
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "suspect_analysis",
                ExistingPeriodicWorkPolicy.KEEP, // Não reeschedula se já existe
                request
            )
        }
    }
}
```

---

## 8. Fase 4 — Interface acessível

### 8.1 Tema com alto contraste e fonte grande

**`ui/theme/Type.kt`** — tipografia acessível:

```kotlin
package com.seuname.vovoguard.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Para sua avó: tudo maior que o padrão
val AccessibleTypography = Typography(
    // Status principal: "Protegida ✓"
    displayLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 48.sp
    ),
    // Contadores e números
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    // Labels e textos secundários
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    // Textos menores (mínimo para baixa visão)
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 26.sp
    )
)
```

**`ui/theme/Color.kt`** — cores de alto contraste:

```kotlin
package com.seuname.vovoguard.ui.theme

import androidx.compose.ui.graphics.Color

// Verde escuro sobre branco: contraste 7:1 (WCAG AAA)
val ProtectedGreen = Color(0xFF1B5E20)
val ProtectedGreenLight = Color(0xFFE8F5E9)

// Vermelho escuro para alertas
val AlertRed = Color(0xFFB71C1C)
val AlertRedLight = Color(0xFFFFEBEE)

// Neutros
val BackgroundWhite = Color(0xFFFFFFFF)
val TextPrimary = Color(0xFF212121)
val TextSecondary = Color(0xFF424242)
val Divider = Color(0xFFBDBDBD)
```

### 8.2 Tela principal

**`ui/screen/HomeScreen.kt`**:

```kotlin
package com.seuname.vovoguard.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.seuname.vovoguard.ui.theme.*
import com.seuname.vovoguard.ui.viewmodel.HomeViewModel

@Composable
fun HomeScreen(viewModel: HomeViewModel) {
    val blockedThisMonth by viewModel.blockedThisMonth.collectAsState(0)
    val recentBlocked by viewModel.blockedNumbers.collectAsState(emptyList())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(modifier = Modifier.height(32.dp))

        // Status principal — o único elemento que sua avó veria se abrisse o app
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    // Acessibilidade: TalkBack vai ler isso para usuários com
                    // deficiência visual
                    contentDescription = "Status do app: Sua avó está protegida"
                },
            colors = CardDefaults.cardColors(
                containerColor = ProtectedGreenLight
            )
        ) {
            Column(
                modifier = Modifier
                    .padding(32.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "✓",
                    style = MaterialTheme.typography.displayLarge,
                    color = ProtectedGreen
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Vovó está\nprotegida",
                    style = MaterialTheme.typography.displayLarge,
                    color = ProtectedGreen,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Contador do mês
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bloqueadas este mês",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = blockedThisMonth.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ProtectedGreen
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Lista de números bloqueados com botão de desbloquear
        Text(
            text = "Números bloqueados",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(recentBlocked) { blocked ->
                BlockedNumberCard(
                    number = blocked.phoneNumber,
                    reason = blocked.reason,
                    onUnblock = { viewModel.unblock(blocked) }
                )
            }
        }
    }
}

@Composable
fun BlockedNumberCard(
    number: String,
    reason: String,
    onUnblock: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = number,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = if (reason == "AUTO") "Bloqueado automaticamente"
                           else "Bloqueado manualmente",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            TextButton(onClick = onUnblock) {
                Text("Desbloquear")
            }
        }
    }
}
```

---

## 9. Fase 5 — Onboarding e permissões

### 9.1 Por que o onboarding é crítico

O `CallScreeningService` exige que o usuário defina manualmente seu app como "serviço de filtragem de chamadas" nas configurações do Android. Sem isso, o app não intercepta nada. O onboarding guia o usuário (você, na instalação) por esse processo.

### 9.2 Verificando e solicitando permissões

**`ui/screen/OnboardingScreen.kt`**:

```kotlin
package com.seuname.vovoguard.ui.screen

import android.Manifest
import android.content.Intent
import android.telecom.TelecomManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService

@Composable
fun OnboardingScreen(onComplete: () -> Unit) {
    val context = LocalContext.current

    // Estado de cada permissão
    var hasContacts by remember { mutableStateOf(false) }
    var hasPhoneState by remember { mutableStateOf(false) }
    var hasCallLog by remember { mutableStateOf(false) }
    var isDefaultScreeningApp by remember { mutableStateOf(false) }

    // Launcher para solicitar múltiplas permissões de uma vez
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasContacts = results[Manifest.permission.READ_CONTACTS] == true
        hasPhoneState = results[Manifest.permission.READ_PHONE_STATE] == true
        hasCallLog = results[Manifest.permission.READ_CALL_LOG] == true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Configuração inicial", style = MaterialTheme.typography.headlineMedium)

        Text(
            "Precisamos de algumas permissões para proteger sua avó.",
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Botão para solicitar permissões básicas
        Button(
            onClick = {
                permissionLauncher.launch(arrayOf(
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.READ_PHONE_STATE,
                    Manifest.permission.READ_CALL_LOG
                ))
            },
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text("1. Conceder permissões")
        }

        // Botão para abrir as configurações do sistema e definir como app padrão
        // Essa parte não pode ser automatizada — o Android exige interação do usuário
        Button(
            onClick = {
                val telecomManager = context.getSystemService<TelecomManager>()
                val intent = Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
                    .putExtra(
                        TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME,
                        context.packageName
                    )
                context.startActivity(intent)
                // Nota: em Android 10+, use a action específica de screening service
            },
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) {
            Text("2. Definir como app de filtragem")
        }

        Spacer(modifier = Modifier.weight(1f))

        // Só mostra o botão de concluir quando tudo estiver configurado
        if (hasContacts && hasPhoneState && hasCallLog) {
            Button(
                onClick = onComplete,
                modifier = Modifier.fillMaxWidth().height(64.dp)
            ) {
                Text("Concluir configuração", style = MaterialTheme.typography.headlineMedium)
            }
        }
    }
}
```

---

## 10. Testes

### 10.1 Testando o DAO com Room in-memory

Room oferece um banco de dados em memória para testes — sem persistência, sem efeitos colaterais:

```kotlin
// Em src/test/java/...
class CallRecordDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: CallRecordDao

    @Before
    fun setUp() {
        // Banco em memória: limpo a cada teste, sem arquivo no disco
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
        dao = db.callRecordDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertAndCountCalls() = runTest {
        // Arrange
        val number = "11912345678"
        val record = CallRecord(
            phoneNumber = number,
            timestamp = System.currentTimeMillis(),
            decision = "SILENCED",
            suspicionScore = 15
        )

        // Act
        dao.insertCall(record)
        val count = dao.countCallsSince(number, 0L)

        // Assert
        assertEquals(1, count)
    }
}
```

### 10.2 Testando o SpamScorer

```kotlin
class SpamScorerTest {

    private lateinit var dao: CallRecordDao
    private lateinit var scorer: SpamScorer

    @Before
    fun setUp() {
        dao = mockk() // usando MockK para mockar o DAO
        scorer = SpamScorer(dao)
    }

    @Test
    fun `numero 0800 deve ter score alto`() = runTest {
        coEvery { dao.countCallsSince(any(), any()) } returns 0
        coEvery { dao.getCallTimestamps(any()) } returns emptyList()

        val score = scorer.calculateScore("08001234567")

        assertTrue(score >= 30) // Mínimo do prefixo 0800
    }

    @Test
    fun `numero que ligou 10 vezes na semana deve ter score alto`() = runTest {
        coEvery { dao.countCallsSince(any(), any()) } returns 10
        coEvery { dao.getCallTimestamps(any()) } returns emptyList()

        val score = scorer.calculateScore("11999999999")

        assertTrue(score >= SpamScorer.THRESHOLD_AUTO_BLOCK)
    }
}
```

### 10.3 Testando o CallScreeningService manualmente

Como serviços de sistema são difíceis de testar automaticamente, use o emulador:

1. No Android Studio, abra o **Device Manager** e crie um emulador com API 29+
2. Instale o app no emulador (`▶ Run`)
3. Use o painel **Phone** do emulador para simular chamadas recebidas
4. Observe o logcat com o filtro `VovoGuard` para ver as decisões em tempo real

---

## 11. Publicação e manutenção

### 11.1 Gerando o APK para a sua avó

Para instalar diretamente no celular dela sem passar pela Play Store:

1. **Build → Generate Signed Bundle/APK → APK**
2. Crie um keystore (guarde em lugar seguro — sem ele não consegue atualizar o app)
3. Copie o APK para o celular dela via cabo USB ou WhatsApp
4. No celular: Configurações → Segurança → **Instalar apps de fontes desconhecidas** (habilitar)
5. Abra o APK no gerenciador de arquivos

### 11.2 Mantendo os prefixos de spam atualizados

Crie um arquivo JSON local no `assets/` com os prefixos:

```json
{
  "telemarketing_prefixes": ["0800", "0300", "4001", "4003"],
  "updated_at": "2025-01"
}
```

Assim você atualiza reinstalando o APK, sem precisar modificar código.

### 11.3 Monitoramento remoto (opcional futura melhoria)

Se quiser receber notificações no seu celular quando um número novo for bloqueado, adicione Firebase Cloud Messaging (FCM) na Fase 3. O app da sua avó envia uma notificação para o seu quando detecta bloqueio automático. Isso é opcional e adiciona complexidade — deixe para depois que o núcleo estiver estável.

---

## 12. Referências e leituras complementares

### APIs Android usadas neste projeto

- **CallScreeningService:** https://developer.android.com/reference/android/telecom/CallScreeningService
- **Room Persistence Library:** https://developer.android.com/training/data-storage/room
- **WorkManager:** https://developer.android.com/topic/libraries/architecture/workmanager
- **ContactsContract:** https://developer.android.com/reference/android/provider/ContactsContract

### Guias de acessibilidade

- **Android Accessibility:** https://developer.android.com/guide/topics/ui/accessibility
- **WCAG 2.1 (contraste):** https://www.w3.org/WAI/WCAG21/Understanding/contrast-minimum
- **Compose e TalkBack:** https://developer.android.com/jetpack/compose/accessibility

### Para aprofundar em arquitetura

- **Guide to app architecture (oficial):** https://developer.android.com/topic/architecture
- **Clean Architecture (Uncle Bob):** conceito geral, não específico do Android, mas muito aplicável
- **Kotlin Coroutines:** https://kotlinlang.org/docs/coroutines-guide.html

### Comunidade

- **r/androiddev** no Reddit — comunidade ativa, boa para dúvidas
- **Android Developers no YouTube** — canal oficial com vídeos sobre todas as APIs usadas aqui
- **Stack Overflow** — tag `android` + `callscreeningservice` para problemas específicos

---

*Documento criado para o projeto VovóGuard. Versão 1.0.*
