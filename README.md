# Idiomas SRS

Aplicativo Android desenvolvido em **Kotlin + Jetpack Compose** para aprendizado acelerado de vocabulário em **Inglês, Espanhol e Italiano**, combinando **Repetição Espaçada (SRS - algoritmo SM-2 adaptado)**, **voz neural realista**, **reconhecimento de fala por microfone** e **auxílio de IA gratuita via OpenRouter**.

---

## Baixar o Aplicativo (APK)

Você pode baixar e instalar o APK diretamente no seu celular Android através do link abaixo:

- **[Baixar Idiomas-SRS-v1.0.apk (Download Direto)](./releases/Idiomas-SRS-v1.0.apk?raw=true)**
- **[Abrir arquivo na pasta `releases/`](./releases/Idiomas-SRS-v1.0.apk)**

### Como instalar no Android
1. Toque no link de download acima pelo navegador do celular (ou transfira o arquivo `.apk` para o aparelho).
2. Abra o arquivo `Idiomas-SRS-v1.0.apk` baixado.
3. Se o Android solicitar, habilite a opção **"Permitir desta fonte"** / **"Fontes desconhecidas"** para o navegador ou gerenciador de arquivos.
4. Conclua a instalação e abra o app **Idiomas SRS**.

> **Requisitos:** Android 7.0 (API 24) ou superior.

---

## Principais Funcionalidades

### 1. Aba Estudar (Treino Ativo e Compreensão Auditiva)
- **Múltipla Escolha (`Escolher`):** 4 alternativas geradas dinamicamente com feedback imediato e registro no SRS.
- **Escrita e Ditado por Voz (`Escrever`):** Digite ou fale no microfone a tradução; inclui validação exata local e avaliação inteligente de sinônimos via IA.
- **Modo Compreensão Auditiva (`Ouvir`):** Oculta temporariamente o texto escrito e reproduz o áudio neural em velocidade normal (`1.0x`) ou reduzida (`0.75x`), com resposta por múltipla escolha ou ditado falado/escrito.
- **Flashcard Clássico (`Flashcard`):** Revelação manual e autoavaliação na escala SuperMemo-2 (0 a 5).
- **Modo Misto Inteligente (`Misto`):** Alterna automaticamente de múltipla escolha para escrita ativa conforme o termo amadurece no SRS.
- **Treino de Pronúncia nos Cards:** Grave sua voz pelo microfone para comparar sua pronúncia com o termo esperado, exibindo similaridade percentual, transcrição reconhecida e registro direto no SRS.
- **Escrita Criativa:** Pratique frases autorais com o termo ativo e receba correção semântica e gramatical da IA.

### 2. Aba Dicionário
- Consulta rápida de palavras cadastradas por idioma e categoria, com pronúncia figurada, contexto cultural e botão de **áudio neural** em cada item.

### 3. Aba Gerador IA (Importação em Massa)
- Adicione múltiplas palavras separadas por vírgula (em Português ou no idioma estudado).
- A IA detecta o idioma de origem, gera tradução bidirecional, pronúncia aproximada, categoria e contexto cultural, com pré-visualização para aprovar cada card antes de salvar.
- **Backup Local Automático:** Exportação redundante em JSON local para proteger seu vocabulário personalizado contra perdas em reinstalações.

### 4. Aba Leitura (Textos, Diálogos em 2 Vozes e Tutor por Voz)
- **Texto Narrativo ou Diálogo (`Diálogo 2 Vozes`):** Gere histórias curtas ou diálogos entre **Voz A** e **Voz B**, ouvindo fala por fala ou o diálogo completo com vozes neurais distintas.
- **Treino de Pronúncia na Leitura:** Selecione trechos ou falas e teste sua pronúncia pelo microfone.
- **Conversa por Voz com Tutor IA:** Fale livremente no idioma de estudo para receber transcrição do que foi dito, correção escrita com dica em português e resposta falada do tutor.

### 5. Aba Progresso (Estatísticas e Bancos de Vocabulário)
- Painel com métricas diárias, gráfico semanal de acertos/erros, comparativo por idioma, lista de palavras que exigem atenção e **Bancos de Vocabulário SRS** por tema e dificuldade com foco seletivo de estudo em um toque.

---

## Inteligência Artificial e Áudio (Custo Zero)

O aplicativo utiliza exclusivamente modelos gratuitos via **OpenRouter**, com cache e fallback offline:

| Função | Modelo / Tecnologia | Observação |
| :--- | :--- | :--- |
| **Texto (primário)** | `xiaomi/mimo-v2-flash:free` | Traduções, avaliação de sinônimos, leitura, diálogos e tutor |
| **Texto (fallback)** | `tngtech/deepseek-r1t2-chimera:free` | Acionado automaticamente se o primário estiver indisponível |
| **Voz Neural (TTS)** | `fish-audio/s3-pro:free` | Áudio MP3 com cache local em disco (até 25 MB) |
| **Transcrição (STT)** | `fish-audio/transcribe-2-pro:free` | Pronúncia, ditado por voz e conversa com tutor |
| **Fallback Offline de Voz** | Android `TextToSpeech` nativo | Usado automaticamente sem internet, sem chave ou em caso de erro |

### Configuração de Chave (Para Compilação Própria)
O app funciona offline para estudos SRS, dicionário e voz nativa do dispositivo. Para habilitar geração de conteúdo IA, voz neural e transcrição ao compilar o código-fonte:
1. Defina `OPENROUTER_API_KEY` nas variáveis/Secrets do ambiente (ou em um arquivo `.env` na raiz do projeto, seguindo `.env.example` — nunca envie chaves reais para o Git).
2. Compile o projeto com `./gradlew assembleDebug` ou `./gradlew exportApk`.

---

## Stack Técnica e Permissões

- **Linguagem e UI:** Kotlin, Jetpack Compose, Material Design 3
- **Arquitetura e Estado:** MVVM, `ViewModel`, Kotlin Coroutines & `StateFlow`
- **Persistência:** Room Database (`WordCard` e `ReviewLog`) + cache local de áudio MP3
- **Rede e Serialização:** Retrofit, OkHttp e Moshi (`ksp`)
- **Permissões Android:**
  - `INTERNET` e `ACCESS_NETWORK_STATE`: comunicação com OpenRouter e detecção de conectividade para fallback offline.
  - `RECORD_AUDIO`: solicitada em tempo de execução somente quando o usuário toca para gravar voz (pronúncia, ditado ou conversa).
