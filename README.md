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

### 1. Aba Estudar (Treino Ativo, Foco e Compreensão Auditiva)
- **Ofensiva Diária (Streak) & Meta Visual:** Acompanhe dias consecutivos (`🔥`), progresso da meta diária configurável e nível de XP.
- **Treino Focado (`Padrão`, `Difíceis`, `Atrasadas`):** Filtre com 1 toque para revisar apenas palavras com maior dificuldade ou revisões vencidas hoje (ou toque diretamente em **Difíceis** / **Para Hoje** no painel).
- **Efeitos Sonoros Musicais Suaves (Offline):** Tons sintetizados no próprio app ao virar cartões, acertar, errar, bater metas/subir de nível e concluir a sequência (com botão rápido de silenciar no topo).
- **Múltipla Escolha (`Escolher`), Escrita/Ditado (`Escrever`), Ouvir (`Ouvir`), Flashcard (`Cartão`) e Misto (`Misto`).**
- **Treino de Pronúncia e Frases de Exemplo com Áudio:** Grave sua fala pelo microfone e gere frases de exemplo contextualizadas com áudio em cada palavra revelada.
- **Resumo de Conclusão da Sequência:** Tela comemorativa ao terminar a rodada com acertos, erros, precisão e início imediato da próxima sequência.

### 2. Aba Dicionário
- Consulta rápida filtrada pelo idioma ativo no cabeçalho, com adição (`+ Nova`), **edição completa**, exclusão, áudio neural e **geração de frases de exemplo com áudio**.

### 3. Aba Escrita (Escrita Criativa)
- Aba dedicada para redigir frases autorais com palavras do idioma selecionado, com sorteio, busca rápida e feedback gramatical da IA (ou análise básica offline).

### 4. Aba Leitura (Textos, Diálogos em 2 Vozes e Tutor por Voz)
- **Texto Narrativo ou Diálogo (`Diálogo 2 Vozes`):** Gere histórias curtas ou diálogos entre **Voz A** e **Voz B**, ouvindo fala por fala ou o diálogo completo com vozes neurais distintas.
- **Treino de Pronúncia na Leitura & Conversa por Voz com Tutor IA:** Pratique trechos ou fale livremente para receber transcrição, correção em português e resposta falada.

### 5. Aba Gerar (Importação em Massa)
- Adicione múltiplas palavras separadas por vírgula (em Português ou no idioma estudado) com geração automática de tradução, pronúncia figurada, categoria e contexto cultural.

### 6. Aba Progresso (Estatísticas, Bancos SRS, Sincronização GitHub, Backup e Configurações)
- Painel com ofensiva/meta diária, métricas, gráfico semanal, comparativo por idioma, **Bancos de Vocabulário SRS**, botão rápido **Atualizar Agora (GitHub)** e **Configurações (⚙️)** com controle de som, meta diária, chave OpenRouter, sincronização com GitHub, **Exportar/Importar Backup em arquivo `.json`** e **Guia do SRS**.

---

## Atualizar Conteúdo e App direto pelo GitHub (Sem Perder Progresso)

Você pode atualizar palavras, exemplos e verificar novas versões direto pelo app:

1. **Conectar uma única vez:** No app instalado, abra **Progresso > ⚙️ Configurações > Atualização Direta do GitHub**, informe seu repositório (ex.: `seu-usuario/Idiomas-SRS` ou a URL do GitHub) e a branch (`main`) e toque em **Salvar e Atualizar do GitHub**.
2. **Atualizar arquivos sem reinstalar:** Sempre que você editar ou adicionar termos em `github_sync/vocabulary_updates.json` no GitHub, basta tocar em **Atualizar Agora** na aba **Progresso**. As novas palavras e frases entram imediatamente no aplicativo **sem reinstalar e mantendo 100% do seu histórico SRS, ofensiva e palavras próprias**.
3. **Quando houver alteração de código/telas (APK):** Ao atualizar `releases/Idiomas-SRS-v1.0.apk` e incrementar `latestVersionCode` em `github_sync/app_manifest.json`, o app exibirá automaticamente um aviso com botão para baixar o novo APK pelo navegador. Instalando por cima (sem desinstalar o app atual), todo o banco de dados e progresso permanecem intactos.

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

### Como Habilitar Transcrição de Voz e IA no App Instalado
O APK publicado no GitHub **não inclui nenhuma chave de API embutida** por segurança. Para usar transcrição de voz, áudio neural e geração por IA no seu celular:
1. Crie uma chave gratuita no painel da [OpenRouter](https://openrouter.ai/keys).
2. No app instalado, abra **Progresso > ⚙️ (Configurações) > Configurar Chave OpenRouter** (ou toque em **Configurar** nos avisos das abas de IA/voz).
3. Cole sua chave — ela é cifrada localmente com **Android Keystore (AES-GCM)** apenas no seu aparelho e bloqueada de backups automáticos em nuvem.

> **Para quem compila pelo código-fonte / AI Studio:** Você também pode definir `OPENROUTER_API_KEY` no painel de **Secrets** (ou `.env` local baseado em `.env.example`, nunca enviado ao Git). Nunca compartilhe publicamente APKs compilados com chaves reais embutidas.

---

## Stack Técnica e Permissões

- **Linguagem e UI:** Kotlin, Jetpack Compose, Material Design 3
- **Arquitetura e Estado:** MVVM modular (`ui/screens/`), `ViewModel`, motor puro `SrsEngine`, Kotlin Coroutines & `StateFlow`
- **Persistência e Segurança:** Room Database v3 (migrações seguras `1→2→3`, seed em `assets/initial_vocabulary.json`), cofre **Android Keystore (AES-GCM)** para credenciais locais e cache de áudio MP3
- **Rede e Serialização:** Retrofit, OkHttp (OpenRouter exclusivo `:free` + GitHub Sync com trava HTTPS/allowlist) e Moshi (`ksp`)
- **Permissões Android:**
  - `INTERNET` e `ACCESS_NETWORK_STATE`: comunicação com OpenRouter/GitHub e detecção de conectividade para fallback offline.
  - `RECORD_AUDIO`: solicitada em tempo de execução somente quando o usuário toca para gravar voz (pronúncia, ditado ou conversa).
