# PRD - App de Treinamento de Vocabulário de Outros Idiomas (Idiomas SRS)

Este documento especifica os requisitos do aplicativo Android de treinamento de vocabulário de línguas estrangeiras (Inglês, Espanhol, Italiano), utilizando um sistema de repetição espaçada (SRS) inteligente, teste de múltipla escolha com 4 opções, áudio neural via Text-to-Speech (TTS), reconhecimento/transcrição de fala via Speech-to-Text (STT) e auxílio exclusivo de IA gratuita via OpenRouter:
- **Modelos de Texto (custo zero):** primário `"nvidia/nemotron-3.5-lightning:free"` e fallback `"~z-ai/glm-latest:free"`.
- **Modelos de Áudio autorizados (custo zero):** síntese neural `"fish-audio/s3-pro:free"` (TTS) com fallback automático para o `TextToSpeech` nativo do Android; e transcrição de fala `"fish-audio/transcribe-2-pro:free"` (STT) com fallback e opção de modo nativo via `SpeechRecognizer` do Android (100% gratuito, offline/on-device, custo zero permanente e imune a restrições de créditos HTTP 402 do OpenRouter).

## 1. Visão Geral do Produto
O **Idiomas SRS** é um aplicativo para celular Android voltado ao aprendizado e difusão de idiomas globais (Inglês, Espanhol e Italiano). Valendo-se de técnicas científicas de memorização (Spaced Repetition System - SRS), o aplicativo ajuda estudantes a memorizarem de forma eficaz palavras, frases, pronúncia e compreensão auditiva através de aprendizado gamificado ativo, voz neural realista, avaliação de fala por microfone e diálogos interativos.

## 2. Funcionalidades Principais

### A. Treinamento de Vocabulário, Áudio Neural (Fish Audio S3 Pro) e Fala (Transcribe 2 Pro)
O usuário treina seu vocabulário diariamente em 6 abas dedicadas (`Estudar`, `Dicionário`, `Escrita`, `Leitura`, `Gerar`, `Progresso`) com as seguintes interações:
1. **Seletor Único de Idioma no Cabeçalho:** O cabeçalho superior concentra a troca entre Inglês, Espanhol e Italiano (exibindo bandeira e progresso aprendido/total), evitando seletores duplicados nas abas internas.
2. **Performance Real do Deck e Cronograma Alinhado:** O painel calcula em tempo real a **Retenção (%)** a partir do histórico de revisões do idioma, a contagem de **Difíceis** (`easinessFactor < 2.45` ou última revisão incorreta) e o total **Para Hoje** sincronizado pelo fim do dia civil com o card `Hoje` do cronograma.
3. **Resumo de Conclusão da Sequência de Desafio:** Ao concluir todas as cartas da rodada atual (ex: 10 palavras), um card de celebração exibe acertos, erros, precisão da rodada e botões para iniciar a próxima sequência ou abrir o painel de progresso.
4. **Áudio Neural com Cache Local e Fallback Offline (`fish-audio/s3-pro:free`):** Botões de áudio nos cards de treino, no dicionário e na leitura reproduzem pronúncia neural realista via OpenRouter. Os áudios MP3 gerados são armazenados em cache local (`cacheDir/neural_tts_cache`, limite LRU de 25 MB) para reuso sem gasto de rede. Em caso de ausência de internet, chave não configurada ou erro na API, o sistema alterna automaticamente para o `TextToSpeech` nativo do Android.
5. **Mapeamento de Múltipla Escolha (4 Opções) e Feedback Construtivo:** Teste interativo com 1 opção correta e 3 distratoras. Ao errar, destaca a resposta correta e registra erro no SRS sem rótulos punitivos de erro de IA.
6. **Cards de Escrita, Ditado por Voz e Avaliação Sem Chave:** O usuário digita ou dita pelo microfone (via `fish-audio/transcribe-2-pro:free`) a tradução correspondente. Se a chave OpenRouter não estiver configurada, uma comparação local por similaridade (Levenshtein >= 75%) valida respostas próximas ou orienta a classificação manual e a configuração da chave no app.
7. **Modo Compreensão Auditiva ("Ouvir"):** Submodo na aba `Estudar` onde o card oculta temporariamente a palavra escrita e reproduz o áudio neural em velocidade normal (`1.0x`) ou reduzida (`0.75x`). O aluno responde escolhendo o significado entre 4 opções ou realizando ditado (digitado ou falado no microfone).
8. **Avaliação de Pronúncia nos Cards com Fallback Nativo (`fish-audio/transcribe-2-pro:free` + `NativeSpeechRecognizer`):** O usuário grava sua fala diretamente no card de treino (mediante permissão `RECORD_AUDIO` solicitada em tempo de execução), capturada em formato PCM WAV 16kHz (`AudioRecord`, com fallback para `MediaRecorder` `.m4a`) e validação de duração mínima e silêncio. A transcrição via `/api/v1/audio/transcriptions` é comparada com o termo esperado (cálculo de similaridade normalizada), exibindo porcentagem de acerto, transcrição reconhecida, opção de registrar diretamente no SRS e feedback visual inline/global de status ou erro junto a cada botão de voz. Caso a API OpenRouter retorne erro de créditos/conta (HTTP 402), cota (HTTP 429) ou ausência de rede, o app aciona automaticamente o `NativeSpeechRecognizer` do Android (100% gratuito e local, em `en-US`, `es-ES`, `it-IT` ou `pt-BR`) e disponibiliza um botão imediato de ação inline "Falar com Voz Nativa do Android (Custo Zero)". O usuário também pode fixar o modo "Nativo Android" nas Configurações do app.
9. **Modo Flashcard Manual (SRS Clássico):** Interface interativa onde a palavra é exibida no idioma selecionado e, ao clicar no card, revela-se a tradução oficial. O usuário pontua a própria retenção com classificações de 0 a 5 integradas diretamente ao algoritmo SuperMemo-2.
10. **Modo Misto Inteligente (Treinador Dinâmico):** Alterna automaticamente o tipo de exercício com base na memorização individual do termo (`Escolher` para termos novos `repetitions == 0` e `Escrever` após consolidação `repetitions > 0`).
11. **Dicionário Interativo com Adição e Edição:** Lista limpa e compacta filtrada pelo idioma selecionado no cabeçalho, botão inline `+ Nova` (sem sobreposição de botão flutuante sobre os cards), reprodução de áudio, exclusão e **edição completa** de palavras cadastradas ou importadas (`WordFormDialog`).
12. **Importador Inteligente em Massa (Aba `Gerar`):** O usuário insere várias palavras separadas por vírgula em massa, permitindo mesclar termos em Português ou diretamente no idioma de estudo. A IA detecta o idioma, gera tradução, pronúncia figurada, categoria e contexto cultural para revisão individual.
13. **Configuração e Validação de Chave OpenRouter no Próprio App (Cofre Android Keystore):** Além da variável `OPENROUTER_API_KEY` em compilação (AI Studio Secrets / `.env`), o usuário pode inserir, testar ou remover sua própria chave gratuita OpenRouter diretamente em **Progresso > Configurações**, com separação explícita entre chave pessoal e chave embutida na compilação. Ao salvar, o app sanitiza o texto, exige o prefixo `sk-or-v1-` (alertando se for chave Gemini `AIza...`), testa a chave em tempo real via `GET https://openrouter.ai/api/v1/key` com mensagens em português para HTTP `401`, `403`, `429` ou falta de conexão, e só fecha o diálogo após validação e gravação confirmada no cofre. A chave salva é exibida mascarada (`sk-or-v1-••••••XXXX`) com campo oculto de senha, botão dedicado **"Testar chave"** e aviso explícito caso uma chave salva falhe ao decifrar. A chave é criptografada com **AES-256-GCM no Android Keystore** (`SecureKeyStoreManager`), com migração automática de preferências legadas e exclusão explícita de backups em nuvem (`backup_rules.xml` / `data_extraction_rules.xml`).
14. **Efeitos Sonoros Musicais Suaves (Offline):** Síntese PCM nativa (`SoundEffectsManager` via `AudioTrack`) reproduz tons musicais suaves sem depender de arquivos externos ou internet ao **virar card**, **acertar**, **errar**, **bater meta/subir de nível** e **concluir sequência**, com atalho rápido de silenciar no cabeçalho e botão de teste nas Configurações.
15. **Ofensiva Diária (Streak) e Meta Visual:** Contabiliza dias consecutivos de estudo pelo motor puro `SrsEngine` (sem desvios de fuso horário ou horário de verão) com base no histórico de revisões, exibindo indicador `🔥 Xd` no cabeçalho e barra de progresso da meta diária personalizável (`5` a `30` revisões/dia) com sistema de níveis por acertos.
16. **Treino Focado em Difíceis e Atrasadas:** Chips dedicados na aba `Estudar` (`Padrão`, `Difíceis`, `Atrasadas`) e atalho direto ao tocar nos indicadores `Difíceis` ou `Para Hoje` do painel de performance para focar apenas nos termos críticos.
17. **Frases de Exemplo com Áudio por Palavra:** Nos cartões revelados de estudo e nos itens expandidos do Dicionário, o usuário pode gerar sob demanda (via `nvidia/nemotron-3.5-lightning:free` / fallback `~z-ai/glm-latest:free`) uma frase curta contextualizada com tradução e reproduzir seu áudio neural/offline.
18. **Atualização Direta do GitHub Segura (Sem Reinstalar e Sem Perder Progresso):** Ao configurar o repositório (`usuario/repo`, URL do GitHub ou URL raw `.json`), um botão dedicado (**Atualizar Agora** na aba `Progresso` e **Salvar e Atualizar do GitHub** nas Configurações) busca `github_sync/vocabulary_updates.json` via protocolo estrito **HTTPS**, validação de domínios permitidos (`github.com`, `raw.githubusercontent.com`, `api.github.com`) e limite de payload de 5 MB, mesclando novas palavras, traduções, categorias e frases de exemplo no banco Room **sem sobrescrever repetições, intervalos SRS, logs de revisão, ofensiva ou palavras personalizadas**. Também verifica `github_sync/app_manifest.json` contra o `BuildConfig.VERSION_CODE` e exibe banner para download seguro do APK via navegador (`Intent.ACTION_VIEW`) caso haja nova versão compilada.

### B. Módulo de Leitura Guiada, Diálogos com 2 Vozes e Conversa por Voz com Tutor IA
Na aba `Leitura`:
- **Texto Narrativo ou Diálogo com Múltiplas Vozes:** O usuário alterna entre gerar uma história curta (`Texto`) ou um diálogo (`Diálogo 2 Vozes`) entre dois falantes distintos (**Voz A** e **Voz B**), com reprodução neural individual por fala ou reprodução contínua do diálogo completo usando vozes distintas do `fish-audio/s3-pro:free`.
- **Treino de Pronúncia por Trecho/Fala:** O usuário pode selecionar ou gravar falas/frases e validar sua pronúncia em tempo real com `fish-audio/transcribe-2-pro:free`.
- **Conversa por Voz com Tutor IA e Correção Escrita:** Painel integrado onde o aluno grava uma fala livre no idioma de estudo (PCM WAV 16kHz); o áudio é transcrito via `fish-audio/transcribe-2-pro:free` em `/api/v1/audio/transcriptions`, o modelo de texto gratuito avalia/corrige a frase por escrito (destacando correção gramatical e dica em português) e gera a resposta conversacional do tutor, reproduzida automaticamente em voz neural, exibindo feedback explícito inline de transcrição, processamento ou erro dentro do próprio painel.

### C. Módulo de Escrita Criativa (Aba `Escrita`)
Dedicado em uma aba própria na barra inferior para foco sem distrações:
- Filtra estritamente as palavras pertencentes ao idioma ativo no cabeçalho (com busca rápida e botão **Sortear**), garantindo coerência linguística.
- O usuário redige frases autorais usando a palavra-alvo e recebe análise gramatical e sugestões do Tutor IA (ou validação local offline caso a chave OpenRouter não esteja configurada).

### D. Sistema de Repetição Espaçada (SRS - Algoritmo SM-2 Adaptado)
Para classificar o conhecimento do usuário e otimizar as revisões:
- Cada item possui parâmetros de desempenho: `intervalDays` (dias), `repetitions` (contagem correta consecutiva) e `easinessFactor` (fator de facilidade).
- Ao acertar (múltipla escolha correta, ditado/escrita correta ou pronúncia aprovada):
  - Se `repetitions == 0`, `interval = 1` dia
  - Se `repetitions == 1`, `interval = 3` dias
  - Se `repetitions > 1`, `interval = interval * easinessFactor` dias
  - Incrementa `repetitions`. O fator de facilidade aumenta ligeiramente.
- Ao errar:
  - `repetitions = 0` (reseta progresso)
  - `intervalDays = 0` (reaparece hoje ou no próximo treino imediatamente)
- *Botão de Simulação de Tempo:* Permite simular o avanço de dias instantâneos para rever novas palavras agendadas no mesmo instante.

### E. Relatórios Diários de Progresso, Configurações, Backup e Hub de Bancos SRS (Aba `Progresso`)
Acompanhamento visual completo e transparente:
- **Cartão de Ofensiva & Meta Diária:** Mostra sequência atual em dias, recorde histórico, meta diária configurável e barra de XP do nível atual.
- **Métricas Chave (Grelha 2x2):** Total estudado hoje, precisão diária em acertos, contagem geral de revisões acumuladas e total de acertos históricos.
- **Gráfico de Barras de Progresso:** Histórico semanal nativo via Canvas apresentando atividade dos últimos 7 dias.
- **Painel Visual de Progresso por Idioma:** Gráfico interativo e responsivo de barras agrupadas apresentando, para cada idioma (Inglês, Espanhol e Italiano), a comparação entre "Palavras Aprendidas" e "Revisões Pendentes", contendo interatividade com tooltip explicativo ao toque do usuário.
- **Dynamic SRS Word Banks Hub:** Painel interativo agrupando todo o vocabulário cadastrado em bancos por categoria temática e nível de dificuldade, permitindo acionar com um clique o "Foco Seletivo de Estudo".
- **Estatísticas por Palavra:** Listagem dinâmica das palavras sob atenção ordenadas pela menor taxa de assertividade.
- **Configurações (⚙️), Proteção de Dados e Sincronização GitHub:** Ativação e teste de efeitos sonoros musicais, ajuste de meta diária, seletor de mecanismo de **Reconhecimento de Voz (STT: Automático vs Nativo Android 100% gratuito)**, gerenciamento da chave gratuita OpenRouter, **Sincronização Direta do GitHub** (repositório/branch, botão imediato de atualização e verificação automática opcional ao abrir o app), **Exportar/Importar Backup em arquivo `.json`** (via Storage Access Framework, sem permissões invasivas), **Restaurar Backup Automático Local** (sistema de persistência completa `FullAppBackupData` que preserva todas as palavras, intervalos, repetições, facilidade, logs de revisão e ofensiva em `context.getExternalFilesDir("backups")` nas atualizações do app) e **Guia Interativo do SRS**.

## 3. Direção Visual e Design (Material 3 - Tema "Vibrant Palette")
A estética é focada na riqueza linguística, com um toque orgânico, moderno e legível utilizando a paleta "Vibrant Palette":
- **Cores principais (Vibrant Palette):**
  - **Primary:** Verde Floresta Vivo (`#41691B`) - Botões principais, ações de destaque e barra de progresso.
  - **Secondary / SecondaryContainer:** Acento verde escuro legível (`#3B6224`) para ícones e textos sobre o contêiner pastel (`#DDE6CD`), usado em pílulas, badges e feedback positivo.
  - **Tertiary / TertiaryContainer:** Terracota legível (`#9E3D36`) para contagens de atenção/erro e ícone de ofensiva sobre contêiner suave (`#FFDAD6`).
  - **Fundo Claro (Background):** Areia Ultra Claro (`#FBFDF8`).
  - **Superfície Variante:** Argila Clara (`#F0F1E8`) - Para campos de texto, seletores e cartões secundários.
  - **Bordas (Outline):** Borda Divisor (`#C5C8BA`).
- **Layout & Cantos:** Rounded corners de **32dp** nos cards de treinamento principais e **24dp** nos botões de controle de SRS e componentes interativos.
- **Identidade & Adornos:** Cabeçalho unificado com super-cabeçalho ("APRENDIZADO MULTI-IDIOMAS"), seletor dropdown do idioma selecionado com progresso, pílula de ofensiva (`🔥 Xd`), atalho de som e avatar.
- **Feedback visual:** Transições com `AnimatedVisibility`, indicadores visuais de gravação/transcrição de voz, barras animadas de meta diária e feedback cromático/sonoro suave.

## 4. Estrutura do Banco de Dados (Room Database v3), Arquitetura Modular e Permissões
1. **`WordCard` e Migrações Blindadas (`1→2`, `2→3`, `1→3`):** ID, palavra estrangeira, tradução original, categorias, idioma, pronúncia, contexto histórico, `exampleSentence`, `exampleTranslation`, intervalDays, repetitions, easinessFactor, nextReviewTimestamp, isUserAdded. O banco não utiliza `fallbackToDestructiveMigration()`, protegendo os dados do aluno com inspeção segura de colunas (`safeAddColumn`), e carrega o vocabulário inicial de forma idempotente a partir de `assets/initial_vocabulary.json` (`VocabularySeedManager`) sem duplicatas.
2. **`ReviewLog`:** ID, wordCardId, timestamp, isCorrect, ratingValue, responseTyped, reviewType.
3. **Arquitetura Modular & Motor SRS Testado:**
   - **Motor SRS Puro (`SrsEngine`):** Isola a matemática SM-2, ofensiva sem desvio de fuso horário e retenção, coberto por testes unitários automatizados (`ExampleUnitTest`).
   - **Camada de IA Unificada (`OpenRouterApiService` / `GeminiManager`):** Código legado da API direta do Gemini removido; todas as chamadas usam exclusivamente OpenRouter (`:free`).
   - **Interface Modular (`ui/screens/`):** Telas separadas em `TrainingScreen.kt`, `DictionaryScreen.kt`, `CreativeWritingScreen.kt`, `ReadingScreen.kt`, `AiGeneratorScreen.kt`, `PerformanceScreen.kt` e `SettingsScreen.kt`, mantendo `MainActivity.kt` enxuta apenas como shell de navegação.
4. **Permissões Android:** `INTERNET` (chamadas OpenRouter e GitHub Sync HTTPS), `ACCESS_NETWORK_STATE` (detecção de modo online/offline para fallback de voz) e `RECORD_AUDIO` (solicitada em tempo de execução apenas quando o usuário aciona captura de microfone para pronúncia, ditado ou conversa por voz). Exportação e importação de backup utilizam Storage Access Framework (`CreateDocument` / `OpenDocument`), sem permissões invasivas ou flags legadas de armazenamento externo.
