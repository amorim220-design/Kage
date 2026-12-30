# KAGE: O Último Trovão

Jogo de luta 2D com espada, de fantasia oriental, para celular Android deitado. Feito em Kotlin com Jetpack Compose, desenhado num Canvas, sem Godot nem Unity. O dono do projeto é o JOHNNY: fale com ele em português do Brasil, em frases simples, sem termos técnicos sem explicar.

## Antes de começar

1. Rode `git fetch` e veja os ramos: `git branch -r --sort=-committerdate`. O trabalho mais novo pode estar num ramo `claude/...` que ainda não entrou no `main`.
2. Trabalhe em ramo próprio (`claude/assunto`), nunca direto no `main`. Só junte no `main` quando o JOHNNY pedir.
3. Leia só o que a tarefa pede. Os arquivos grandes são `KageGameEngine.kt`, `KageWorldCanvas.kt`, `EnemyDirector.kt` e `SwordCombatController.kt`.

## Onde fica cada coisa

Código em `app/src/main/java/com/example/game/`:

| Pasta | O que tem |
|---|---|
| `model/` | Números e dados: `GameConstants.kt` (movimento), `SwordMoves.kt` (golpes), `Difficulty.kt`, `KageStyle.kt` (as versões do Kage), `ActionButtons.kt` |
| `engine/` | Regras: `KageGameEngine.kt` (motor), `SwordCombatController.kt` (espada), `EnemyDirector.kt` (inimigos e chefe), `Training.kt` (arena), `Storm.kt` (relâmpagos) |
| `render/` | Desenho do mundo, dos corpos, da luz e dos efeitos |
| `ui/` | Menu, botões na tela, HUD, dificuldade e arena |
| `assets/`, `audio/` | Carregam imagens e sons |

Fora do código do jogo:

- `app/src/main/assets/`: imagens e sons que o jogo usa. Cada versão do Kage é uma pasta em `assets/kage/`.
- `ferramentas/`: scripts Python que preparam imagens e sons. O comentário no topo de cada um explica o uso.
- `simulador/`: roda o motor e o desenho no computador, sem Android.
- `public/assets/aistudio/`: a bíblia (`KAGE_01`), o plano técnico (`KAGE_03`) e as artes originais.

Os documentos `KAGE_01` e `KAGE_03` valem para história, visual e números de partida. O `KAGE_03` fala em PC, Godot e Unity porque é anterior à escolha: vale o que está no código.

## Regras do jogo

Estão no código e quase todas têm teste. Não mude sem o JOHNNY pedir:

- **A dificuldade muda só os inimigos.** Kage tem os mesmos golpes, a mesma corrida e a mesma janela de aparo em todos os modos.
- **Nenhum toque se perde.** Os toques ficam guardados em ordem, mesmo quando o acerto congela a tela, e um golpe passa ao outro antes de acabar.
- **O golpe acerta junto com o desenho do golpe**, tanto o de Kage quanto o do Guardião.
- **Os inimigos avisam antes de bater**, com brilho nos olhos e na arma, e não atacam de fora da tela.
- **Os relâmpagos nunca piscam depressa.** É proteção para quem tem sensibilidade a luz: siga os limites de `Storm.kt`.
- **Os botões não se sobrepõem nem saem da tela**, em nenhum tamanho de celular.
- **As três versões do Kage** (normal, armadura e trovão) têm os mesmos golpes e botões; mudam a força, a velocidade e o alcance. Só a normal não tem poder.

## Arte e som

- Use as artes do projeto. Nada de quadrado colorido, personagem genérico ou imagem provisória sem avisar.
- A luta tem de ser legível no celular. Confira o brilho e o contraste numa foto.
- Cores: grafite `#242934`, índigo `#263B60`, cobre `#B8794C`, eletricidade `#5DE7FF`, violeta `#915CD6`, âmbar `#EDB965`.
- Os desenhos olham para a direita. As medidas estão no topo de `KageLook.kt`.
- Prefira refazer imagens e sons pelo script de `ferramentas/` a editar o resultado à mão.
- Todo som novo precisa de licença que permita vender o jogo. Anote a fonte em `ferramentas/SONS.md`.

## Como testar

**Testes das regras** (precisa do Android SDK e de `debug.keystore` na raiz; o comando que cria a chave de teste está em `.github/workflows/android-debug.yml`):

```bash
./gradlew testDebugUnitTest assembleDebug -PkageTeste=true
```

`-PkageTeste=true` instala o app de teste ao lado do original, sem substituir.

**Simulador**, para ver um golpe ou uma luta sem Android (Java 21; `ffmpeg` só para vídeo):

```bash
cd simulador
../gradlew -p . installDist
build/install/simulador/bin/simulador --fita=0.3:ATAQUE,0.6:PESADO --alvos=2 --tempo=2 --fotos=0.7 --pasta=saida
```

As outras opções estão no topo de `simulador/src/main/kotlin/Main.kt`. Para saber se uma mudança deixou o jogo difícil ou fácil demais, use `--campanha=N`, que joga N partidas como pessoas de habilidades diferentes. Não envie a pasta `saida`.

**No GitHub:** o fluxo `APK de teste` monta o app, roda os testes e joga num Android emulado. Ele só roda nos ramos listados em `android-debug.yml`. O APK e as fotos vão para o ramo `claude/saida-de-teste`, que é apagado e refeito a cada vez: nunca trabalhe nele.

Ao mudar uma regra do jogo, ajuste ou crie o teste dela. Ao mudar algo visual, olhe a foto antes de dizer que ficou bom.

## Desempenho

- A meta é 60 FPS num celular de verdade. O emulador do GitHub não tem placa de vídeo e marca uns 10 FPS: esse número não serve para julgar.
- Não prometa fluidez sem medida. Peça ao JOHNNY o FPS que aparece no canto da tela durante uma luta.
- No que roda a cada quadro (`engine/` e `render/`), evite criar objetos e carregar imagens.

## Não mexer

- As partes `signingConfigs` e `signingConfig` de `app/build.gradle.kts`: o AI Studio depende delas.
- O `applicationId`: mudar cria outro app no celular.
- Nunca envie chaves, senhas, `.env` ou arquivos `.jks` e `.keystore`. O repositório é público.

## Jeito de escrever

- Comentários do app em inglês; ferramentas, simulador e mensagens de commit em português.
- Textos que o jogador lê sempre em português do Brasil.
- Reaproveite o que existe antes de criar arquivo novo ou biblioteca nova.

## Ao terminar

Diga em poucas linhas o que mudou, o que foi testado e o que ficou de fora. Não diga que testou o que não testou.
