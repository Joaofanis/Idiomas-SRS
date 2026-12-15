# PRD - App de Treinamento de Vocabulário de Outros Idiomas (Idiomas SRS)

Este documento especifica os requisitos do aplicativo Android de treinamento de vocabulário de línguas estrangeiras (Inglês, Espanhol, Italiano), utilizando um sistema de repetição espaçada (SRS) inteligente, teste de múltipla escolha com 4 opções, áudio neural via Text-to-Speech (TTS), reconhecimento/transcrição de fala via Speech-to-Text (STT) e auxílio exclusivo de IA gratuita via OpenRouter:
- **Modelos de Texto (custo zero):** primário `"xiaomi/mimo-v2-flash:free"` e fallback `"tngtech/deepseek-r1t2-chimera:free"`.
- **Modelos de Áudio autorizados (custo zero):** síntese neural `"fish-audio/s3-pro:free"` (TTS) e transcrição `"fish-audio/transcribe-2-pro:free"` (STT), com fallback automático offline para o `TextToSpeech` nativo do Android quando sem rede ou chave API.

## 1. Visão Geral do Produto
O **Idiomas SRS** é um aplicativo para celular Android voltado ao aprendizado e difusão de idiomas globais (Inglês, Espanhol e Italiano). Valendo-se de técnicas científicas de memorização (Spaced Repetition System - SRS), o aplicativo ajuda estudantes a memorizarem de forma eficaz palavras, frases, pronúncia e compreensão auditiva através de aprendizado gamificado ativo, voz neural realista, avaliação de fala por microfone e diálogos interativos.

## 2. Funcionalidades Principais

### A. Treinamento de Vocabulário, Áudio Neural (Fish Audio S3 Pro) e Fala (Transcribe 2 Pro)
O usuário treina seu vocabulário diariamente nas abas existentes (`Estudar`, `Dicionário`, `Gerador IA`, `Leitura`, `Progresso`) com as seguintes interações:
1. **Escolha de Idioma:** O usuário pode praticar Inglês, Espanhol ou Italiano, tendo tradução direta e suporte integrado.
2. **Áudio Neural com Cache Local e Fallback Offline (`fish-audio/s3-pro:free`):** Botões de áudio nos cards de treino, no dicionário e na leitura reproduzem pronúncia neural realista via OpenRouter. Os áudios MP3 gerados são armazenados em cache local (`cacheDir/neural_tts_cache`, limite LRU de 25 MB) para reuso sem gasto de rede. Em caso de ausência de internet, chave não configurada ou erro na API, o sistema alterna automaticamente para o `TextToSpeech` nativo do Android.
3. **Mapeamento de Múltipla Escolha (4 Opções):** Um teste interativo com 1 opção correta e 3 opções distratoras (erradas) geradas dinamicamente. Ao selecionar a correta, registra acerto (SRS). Caso escolha incorreta, sinaliza a resposta certa em verde e registra erro (SRS).
4. **Cards de Escrita e Ditado por Voz (Traduzir):** O usuário digita ou dita pelo microfone (via `fish-audio/transcribe-2-pro:free`) a tradução correspondente ao termo em estudo. Possui correção exata automatizada ou com flexibilidade inteligente via IA para analisar sinônimos e respostas semanticamente similares.
5. **Modo Compreensão Auditiva ("Ouvir"):** Submodo na aba `Estudar` onde o card oculta temporariamente a palavra escrita e reproduz o áudio neural em velocidade normal (`1.0x`) ou reduzida (`0.75x`). O aluno responde escolhendo o significado entre 4 opções ou realizando ditado (digitado ou falado no microfone).
6. **Avaliação de Pronúncia nos Cards (`fish-audio/transcribe-2-pro:free`):** O usuário grava sua fala diretamente no card de treino (mediante permissão `RECORD_AUDIO` solicitada em tempo de execução). A transcrição é comparada com o termo esperado (cálculo de similaridade normalizada), exibindo porcentagem de acerto, transcrição reconhecida e opção de registrar diretamente no SRS.
7. **Modo Flashcard Manual (SRS Clássico):** Uma interface interativa onde a palavra é exibida no idioma selecionado e, ao clicar no card, revela-se a tradução oficial. O usuário pontua a própria retenção com classificações de 0 a 5 integradas diretamente ao algoritmo SuperMemo-2.
8. **Modo Misto Inteligente (Treinador Dinâmico):** Alterna automaticamente o tipo de exercício com base na memorização individual do termo (`Escolher` para termos novos `repetitions == 0` e `Escrever` após consolidação `repetitions > 0`).
9. **Importador Inteligente em Massa (IA):** O usuário insere várias palavras separadas por vírgula em massa, permitindo mesclar termos em Português (que a IA traduzirá para o idioma de destino) ou diretamente no idioma de estudo (Inglês, Espanhol ou Italiano). A IA detecta automaticamente o idioma original de cada termo fornecido, aplicando tradução correspondente bidirecional, pronúncia figurada aproximada estruturada, categorização automática inteligente, contexto cultural fascinante, e disponibilizando os termos para estudo imediato de SRS após preview para aprovação individual. **Camada de Resiliência Local (Backup Extra):** Persistência redundante e automatizada de segurança em JSON local para restauração automática ao inicializar o app.

### B. Módulo de Leitura Guiada, Diálogos com 2 Vozes e Conversa por Voz com Tutor IA
Na aba `Leitura` (sem criação de novas abas na barra inferior):
- **Texto Narrativo ou Diálogo com Múltiplas Vozes:** O usuário alterna entre gerar uma história curta (`Texto`) ou um diálogo (`Diálogo 2 Vozes`) entre dois falantes distintos (**Voz A** e **Voz B**), com reprodução neural individual por fala ou reprodução contínua do diálogo completo usando vozes distintas do `fish-audio/s3-pro:free`.
- **Treino de Pronúncia por Trecho/Fala:** O usuário pode selecionar ou gravar falas/frases e validar sua pronúncia em tempo real com `fish-audio/transcribe-2-pro:free`.
- **Conversa por Voz com Tutor IA e Correção Escrita:** Painel integrado onde o aluno grava uma fala livre no idioma de estudo; o áudio é transcrito via `fish-audio/transcribe-2-pro:free`, o modelo de texto gratuito avalia/corrige a frase por escrito (destacando correção gramatical e dica em português) e gera a resposta conversacional do tutor, reproduzida automaticamente em voz neural.

### C. Módulo de Escrita Criativa
Estimula o aprendizado ativo e profunda retenção de termos:
- O usuário escolhe termos de vocabulário ativos para redigir frases autorais ou pequenos parágrafos contextualizados.
- Um corretor inteligente via IA avalia a adequação semântica e gramatical das frases redação por redação, retornando feedbacks estruturados do "Guia IA".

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

### E. Relatórios Diários de Progresso Detalhados e Hub de Bancos de Vocabulário SRS
Acompanhamento visual completo e transparente:
- **Métricas Chave (Grelha 2x2):** Total estudado hoje, precisão diária em acertos, contagem geral de revisões acumuladas e tempo total estimado dedicado aos treinos em minutos.
- **Gráfico de Barras de Progresso:** Histórico semanal nativo via Canvas apresentando acertos e erros cotidianos.
- **Painel Visual de Progresso por Idioma (Recharts-Inspired):** Gráfico interativo e responsivo de barras agrupadas apresentando, para cada idioma (Inglês, Espanhol e Italiano), a comparação entre "Palavras Aprendidas" e "Revisões Pendentes", contendo interatividade com tooltip explicativo ao toque do usuário.
- **Dynamic SRS Word Banks Hub:** Painel interativo agrupando todo o vocabulário cadastrado em bancos por categoria temática e nível de dificuldade, permitindo acionar com um clique o "Foco Seletivo de Estudo".
- **Estatísticas por Palavra:** Listagem dinâmica das palavras sob atenção ordenadas pela menor taxa de assertividade.

## 3. Direção Visual e Design (Material 3 - Tema "Vibrant Palette")
A estética é focada na riqueza linguística, com um toque vibrante, moderno e sofisticado utilizando a paleta de cores "Vibrant Palette":
- **Cores principais (Vibrant Palette):**
  - **Primary:** Verde Floresta Vivo (`#41691B`) - Representa vitalidade e frescor.
  - **Secondary:** Verde Pastel Claro (`#DDE6CD`) - Utilizado em pílulas, badges dinâmicos e contêineres e na interface de acerto.
  - **Tertiary:** Vermelho/Rosa Suave/Pastel (`#FFDAD6`) - Utilizado na interface de erro/revisão imediata.
  - **Fundo Claro (Background):** Areia Ultra Claro (`#FBFDF8`).
  - **Superfície Variante:** Argila Clara / Acinzenta (`#F0F1E8`) - Para campos de texto modernos e fundos de botões/divisores.
  - **Bordas (Outline):** Borda Divisor (`#C5C8BA`).
- **Layout & Cantos:** Rounded corners de **32dp** nos cards de treinamento principais e **24dp** nos botões de controle de SRS e componentes interativos.
- **Identidade & Adornos:** Header estilizado com super-cabeçalho ("APRENDIZADO IA"), título do idioma selecionado e badge de gamificação com barra de progresso de nível baseado em XP.
- **Feedback visual:** Transições com `AnimatedVisibility`, indicadores visuais de gravação/transcrição de voz e feedback cromático suave (verde para acerto, vermelho/terracota para erro).

## 4. Estrutura do Banco de Dados (Room Database) e Permissões
1. **`WordCard`**: ID, palavra estrangeira, tradução original, categorias, idioma, pronúncia, contexto histórico, intervalDays, repetitions, easinessFactor, nextReviewTimestamp, isUserAdded.
2. **`ReviewLog`**: ID, wordCardId, timestamp, isCorrect, ratingPercent (0 a 100), responseTyped.
3. **Permissões Android:** `INTERNET` (chamadas OpenRouter), `ACCESS_NETWORK_STATE` (detecção de modo online/offline para fallback de voz) e `RECORD_AUDIO` (solicitada em tempo de execução apenas quando o usuário aciona captura de microfone para pronúncia, ditado ou conversa por voz).
