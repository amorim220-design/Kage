# KAGE — O Último Trovão
## Bíblia de produção e roteiro integral — versão 1.0

**Conceito original | Português brasileiro | Campanha single-player**

Este documento define o jogo completo na escala proposta: 12 capítulos, quatro atos, 12 chefes, 28 arquétipos de inimigos, seis armas, uma campanha linear com desvios opcionais e dois desfechos. O catálogo de prompts (arquivo 02) usa os mesmos IDs. A matriz de produção (arquivo 03) define implementação, testes, áudio e entregas. Nomes, números e escopo são decisões criativas iniciais; valores de balanceamento e duração devem ser confirmados no protótipo. Imagens e jogo ainda não foram produzidos.

## 1. Visão criativa

Um hack and slash de fantasia oriental original, com combate rápido e responsivo, golpes de katana, raios, esquivas e cenários contínuos, sem plataformas quadradas flutuando. A câmera acompanha lateralmente um personagem que corre, luta, escala e atravessa o mundo em um plano 2D; a arte transmite volume e profundidade por iluminação, materiais, perspectivas, animação e camadas de parallax.

Pilares:
1. Velocidade com controle: movimentos fluidos, resposta imediata, leitura clara dos ataques.
2. Poder conquistado: inicia com equipamentos simples; termina combinando habilidades aprendidas.
3. Mundo físico: inclinações, degraus, pontes, portas, troncos, telhados, paredes e ruínas integradas à arquitetura.
4. Espetáculo legível: rastros e relâmpagos iluminam materiais, mas não escondem perigos.
5. História por ação: diálogos breves, narrativa ambiental e cenas dirigidas, sem interromper desnecessariamente o combate.

Público: jogadores adolescentes mais velhos e adultos fãs de ação, com violência fantástica não gráfica por padrão. Não é mundo aberto nem jogo de serviço contínuo. Meta inicial PC e controles; interface adaptável a dispositivos móveis posteriormente. Não depender de mecânicas de outro jogo específico.

## 2. O universo

O arquipélago fictício de Arashi é sustentado por três Corações da Tormenta: Pulso (vida), Memória (vontade) e Horizonte (equilíbrio). Os antigos guardiões os separaram após uma guerra contra o Vazio, força que apaga lembranças e vínculos. O general Shuren decidiu reuni-los à força para acabar com a mortalidade. Seu ritual rompeu o selo e sua consciência foi parasitada pelo Eclipse. A noite se tornou permanente e a corrupção transformou habitantes, fauna e estruturas. Shuren construiu uma rede de quatro pilares de drenagem: fornalha, farol, observatório e cidadela. Eles alimentam o ritual no Palácio do Eclipse.

Kage, outrora guardião do Pulso, participou da abertura do selo ao confiar em Shuren. Tentou fechar a fenda e morreu. Sua irmã Hana preservou uma centelha dele e a entregou à artesã Mei. Três anos depois, a tempestade devolve Kage à vida. Ele perdeu parte das lembranças; o jogador descobre que não é um eleito inocente, mas alguém responsável pelo desastre. O poder elétrico é a energia vital dos Corações, não magia ilimitada. O tema central é reparar o passado sem apagar o preço da responsabilidade.

Cronologia: há 300 anos: criação dos selos; há 12 anos: Kage e Hana entram na ordem; há 3 anos: ruptura; agora: ressurreição, recuperação dos três Corações e confronto final. Duração narrativa: três noites e uma alvorada.

## 3. Elenco e relações

| ID | Personagem / identidade | Biografia, visual e função dramática |
|---|---|---|
| H01 | Kage (herói) | 27 anos, cabelo preto curto desalinhado, olhos âmbar, cicatriz na sobrancelha esquerda, armadura lamelar grafite, tecido índigo, máscara inferior escura removível, faixa branca de guarda, um único símbolo circular quebrado no peito. Katana de aço azulado. Silhueta triangular, leve; braço esquerdo marcado por veios elétricos azuis. Culpa e redenção. |
| H02 | Hana | 29 anos, irmã de Kage, guardiã do Horizonte desaparecida. Cabelo preto preso, manto branco envelhecido, braçadeiras de cobre. Capturada porque conhece a forma de selar a fenda. Rejeita sacrifícios impostos. Atua nas cenas e no suporte final, não é controlável. |
| H03 | Mei | 55 anos, artesã, cabelo grisalho preso, avental de couro queimado, óculos redondos, braço protético mecânico de bronze. Forja, tutoriais, aprimoramentos e alívio emocional discreto. |
| H04 | Taro | 17 anos, mensageiro, poncho ocre, bolsa de mapas, cabelo castanho curto. Sobrevivente que guia Kage até abrigos. Começa desconfiado e torna-se testemunha da reconstrução. |
| H05 | Nami | Espírito da tempestade em forma de raposa translúcida com três marcas luminosas e cauda única de névoa azul. Guia sem combate próprio; ensina poderes e revela fragmentos. |
| H06 | Shuren | 48 anos, antigo mentor, cabelos grisalhos compridos, rosto austero, armadura vinho e bronze, espada pesada escura. Humano manipulador, desejava evitar novas mortes. Seu corpo torna-se receptáculo do Eclipse (B12). |
| H07 | Eclipse | Entidade sem rosto humano, sombra com linhas de luz violeta e máscara oval rachada, representa a negação da memória. Não é um segundo chefe separado: manifesta-se através de Shuren no clímax. |
| H08 | Ren | 34 anos, capitão sobrevivente, armadura verde-ferrugem e lança, cabelo raspado. Defende os refugiados, ajuda na cidadela; sua versão corrompida não aparece. |

Direção de atuação: Kage fala pouco, frases diretas; Hana firme e afetuosa sem idealizá-lo; Mei pragmática; Taro curioso; Shuren calmo e persuasivo; Eclipse fala com ecos de vozes perdidas. Nami comunica imagens e breves frases. Não há romance obrigatório.

## 4. Estrutura da campanha

Atos: I — O despertar (01–03); II — As cicatrizes do reino (04–06); III — A verdade sob a tempestade (07–09); IV — O último trovão (10–12).
Cada fase tem entrada, exploração, combate, trecho de travessia, ponto seguro, luta de chefe e conclusão. Os números de grupos abaixo são base de implementação; reinícios de checkpoint não precisam repor inimigos únicos derrotados antes dele. O caminho principal sempre é identificável; desvios retornam ao percurso.

### F01 — A aldeia sem amanhecer (35–45 min)
**Objetivo narrativo:** despertar e encontrar Mei. Chuva noturna, casas de madeira queimadas, barro, lanternas azuladas. Coração ainda distante.
- C01 abertura: travelling sobre aldeia vazia; um raio acerta sino rachado, Kage desperta sob um templo caído. Nami: “Você voltou. O mundo não.”
- Z01 sepultura: tutorial de locomoção, corrida, salto sobre viga, queda controlada, ataque em boneco. Recolhe espada W01.
- Z02 rua dos ferreiros: 2 E01, depois 1 E01 + 1 E02. Câmera reduz enquadramento durante combate. Ensina esquiva, bloqueio e barra de energia. Taro surge atrás de porta: “A ponte caiu. A ferreira ainda está viva.”
- Z03 moinho: sobe rampa, degraus e escada vertical; 2 E02 e 1 E03. Desvio sob moinho: R01 (registro de evacuação); retorno por escada.
- Z04 santuário: checkpoint, 2 E01 + E03, travessia de ponte quebrada com salto curto. Mei lança fio de cobre para Kage acessar portão.
- B01 Guardião de Cinzas: antigo guardião de madeira e pedra, 2 etapas; arena do sino. Braços pesados com sinal luminoso, onda rasteira saltável e janela após pancada dupla; segunda etapa cria linhas de cinzas lentas. Ensina contra-ataque.
- C02 Mei: “Sua lâmina está inteira. Você, nem tanto.” Libera abrigo A01 e habilidade P01 Corte Relâmpago. Nami aponta a floresta. Saída pelo portão.
- Provas: jogador identifica ataque telegrafado, consegue vencer sem usar poder. Recompensa: 1 núcleo de forja; R01 opcional.

### F02 — A floresta dos ecos (40–50 min)
**Objetivo:** seguir rastros da guarda e proteger Taro. Troncos úmidos, raízes, riachos e luz de fungos.
- Z01 trilha: E04 isolado; depois 2 E04. C03 Taro: “As árvores repetem nomes de quem sumiu.”
- Z02 ravina: descida em raízes, salto de pedra em pedra; E05 e E02. Ensina golpe aéreo. Desvio em gruta com R02 (lista de guardiões).
- Z03 lago raso: E06 + 2 E04, água visualmente reativa; a corrente empurra lentamente só em trecho sinalizado. Passa por tronco inclinado; ativa checkpoint em torre.
- Z04 clareira: 1 E05 + 1 E06; mini desafio de perseguição, Taro atravessa primeiro pela margem segura; Kage não precisa escoltá-lo com temporizador.
- B02 Devorador de Ecos: cervo monstruoso de casca e cristal. Investidas horizontais, galhadas elétricas com marcação de chão; segunda etapa cria dois ecos frágeis com brilho diferente do corpo real. Aproveitar janela após choque em rocha.
- C04 Kage toca medalhão caído: fragmento de Hana “Não entregue os três a ele.” Libera P02 Passo de Faísca, que atravessa pequenas lacunas marcadas, não paredes sólidas. Obtém núcleo.
- Saída pelo leito de rio até o templo.

### F03 — O templo do Pulso (45–55 min)
**Objetivo:** recuperar o primeiro Coração. Escadarias, colunas de pedra, salas com lanternas e chuva.
- Z01 pátio: 2 E07, 1 E08 na escadaria. Ensina aparo. C05 Nami: “O Pulso reconhece a mão que o partiu.”
- Z02 biblioteca: E09 em varanda de escada, E07 no solo; ativa duas alavancas para abrir grade. Desvio R03 (ata de selamento) por nicho lateral.
- Z03 terraço: 2 E07 + E08; corta corda de ponte real, atravessa. Checkpoint; interação com mural revela Kage com Shuren.
- Z04 antecâmara: E09 e E08, espaço seguro para reconfigurar habilidade.
- B03 Abade de Bronze: duelista de armadura ceremonial, lança articulada. Estocada, varredura e guarda que exige ataque pesado ou aparo; segunda etapa com três golpes em cadência visual. Sem invulnerabilidade durante recuperação.
- C06 ao vencer, Pulso retorna à espada. Flashback: Shuren “Com os três, ninguém precisará morrer.” Kage “Eu abri o selo.” Nami: “Então você sabe o que deve fechar.”
- Libera Coração 1/3, P03 Corrente Voltaica e W02. Mei desloca forja para abrigos. Ato I encerrado.

### F04 — O cânion dos sinos (40–50 min)
**Objetivo:** alcançar a rede de drenagem. Rochas ocres, pontes suspensas, vento, torres com sinos.
- C07 Ren encontra Kage: “O general ainda transmite ordens. Mas para quem?”
- Z01 escada esculpida: E10 + E02; escalada lateral de parede sinalizada e subida por beirada.
- Z02 ponte de corda: 2 E10, E11 alado. O vento é anunciado por bandeiras antes do empurrão; não interfere em ataque fixo. Desvio em nicho por trilho antigo: R04 (ordens militares).
- Z03 torre: E12 no piso, E11 no nível superior. Break de combate no topo, checkpoint. Aciona sino para abrir portão.
- Z04 desfiladeiro: E10 + E12, corrida e salto de rocha com P02; rota acessível com travessia alternativa.
- B04 Asas de Ferro: criatura de penas metálicas ancorada na torre. Rasante, plumas em cone, garras; aterrissa após cada sequência. Etapa 2 alterna lados, alerta por sombra.
- C08 Ren: “A fornalha alimenta uma máquina. Desative-a.” Libera P04 Queda do Trovão, núcleo e rota industrial.

### F05 — A fornalha dos desaparecidos (45–60 min)
**Objetivo:** desligar o primeiro pilar. Fábricas de pedra, engrenagens, cobre, vapor, canais de metal incandescente.
- Z01 doca: 2 E13 + E14, tutorial de ruptura de armadura. C09 Mei: “Eu construí uma peça dessa máquina. Nunca soube para quê.”
- Z02 corredor de válvulas: E15 e E13. Vapor com ciclos anunciados e passarela segura; desligar duas válvulas. Desvio sala de ferramentas R05 (projeto roubado).
- Z03 elevador de carga: duas ondas, E13+E14 e E15+E13; não respawn durante a luta. Escadas laterais levam ao checkpoint.
- Z04 núcleo: E14 + E15, interrompe drenagem ao interagir com painel após combate.
- B05 Colosso da Forja: autômato de cobre; martelo lento, escória destacada no chão, caldeira exposta após descarga. Etapa 2 gira esteira (velocidade baixa, margem segura), corta vapor em setores. Derrota abre tampa da máquina.
- C10 prisioneiros escapam pelos elevadores; Mei promete reaproveitar peças apenas para defesa. Pilar 1/4 apagado, libera P05 Guarda Tempestuosa, W03 e núcleo. Saída por túnel ao mar.

### F06 — O porto das almas (40–55 min)
**Objetivo:** destruir farol e recuperar Memória. Porto sob chuva, barcos encalhados, água escura e redes.
- C11 Taro reencontra placa do barco do pai. “Se a maré os trouxe, pode levar a memória também?”
- Z01 cais: 2 E16 e E17; salta tábuas sem plataformas soltas, passa por baixo de rede.
- Z02 armazéns: E18 + 2 E16, cordas e escadas reais. Desvio cabine: R06 (manifesto de passageiros).
- Z03 casco inclinado: E17 e E18; ondas anunciam inundação de áreas baixas; aguarda em convés seguro. Checkpoint no farol.
- Z04 farol: E16 + E18; sobe escada espiral representada por perfil e transições de profundidade automáticas, sem controle Z.
- B06 A Vigia Afogada: armadura náutica com manto líquido; arpão em linha, onda baixa, poças marcadas. Etapa 2 invoca uma E17 por ciclo, máximo uma ativa.
- C12 Kage devolve ao Taro o manifesto (fala variante se R06 coletado; sem bloquear história). Memória mostra Hana viva no palácio. Nami: “Não confunda lembrar com reviver.”
- Coração 2/3, pilar 2/4, P06 Lâmina de Pulso, núcleo e W04. Fim do Ato II.

### F07 — A montanha do silêncio (45–55 min)
**Objetivo:** atingir o observatório. Pinheiros congelados, gelo rochoso, ruínas e vento.
- C13 Kage: “Hana está viva. Por que ele não a libertou?” Mei: “Porque ela pode dizer não.”
- Z01 trilha: E19 e E04, gelo sinalizado altera aceleração apenas fora da arena; E20 em trecho de subida.
- Z02 muralha: E19 + E20; corrimões, beiradas e escalada em marcas físicas; desvio em abrigo R07 (carta de Hana).
- Z03 gruta: 2 E21 + E19; cristais escurecem ao detectar ataque; checkpoint. Alternativa acessível à sequência de saltos.
- Z04 crista: E20 + E21, investidas de neve marcadas; entrada do círculo de pedras.
- B07 Monge de Sal: antigo asceta coberto de gelo branco; bastão, explosão circular sinalizada, pilares de gelo quebráveis. Etapa 2 imita posição antiga de Kage, ataques atrasados, sinal de som/visual.
- C14 memória de Hana recusando reunir Corações; Kage admite ter acreditado no mentor. Libera P07 Ascensão, salto impulsionado permitido em pontos de travessia, e núcleo.

### F08 — O observatório partido (40–50 min)
**Objetivo:** desativar terceiro pilar e aprender verdade. Astrolábios gigantes, salas circulares, mapas celestes, crepúsculo violetado.
- C15 Mei pelo rádio de cobre: “As estrelas não sumiram. A máquina está cobrindo o céu.”
- Z01 pátio: E22 + E07. Ativa lente para iluminar rota.
- Z02 galeria: E23 e E22; alavanca gira segmento de escada; desvio R08 (mapa dos quatro pilares).
- Z03 mecanismo: E24 + 2 E22; roda de pedra com passarela; sem plataformas mágicas. Checkpoint.
- Z04 câmara de lentes: E23 + E24, alinha três lentes numeradas por ícones; dica opcional automática após 60 s.
- B08 Astrônoma Oca: máscara de porcelana e anéis flutuantes; feixes com prévia no solo, orbes rastreáveis, teleporte sempre com brilho de chegada. Etapa 2 combina duas linhas, mantendo zona segura.
- C16 projeção mostra Shuren usando a energia para manter o Vazio aberto. Pilar 3/4; P08 Prisão de Raios, núcleo. Destino: campo de guerra.

### F09 — O campo das mil bandeiras (45–60 min)
**Objetivo:** recuperar Horizonte. Campo enevoado, trincheiras antigas, estandartes rasgados, muralha de túmulos.
- C17 Ren: “Não foram monstros que começaram isso. Foram ordens.”
- Z01 estrada militar: E25 + E10; barricadas destrutíveis; marcha lateral.
- Z02 trincheiras: 2 E26, E25; rampa de terra, salto sobre vala, ponte de tábuas. Desvio R09 (declaração de testemunha).
- Z03 memorial: E27, depois 2 E25; checkpoint e cena curta de Kage reconhecendo os nomes.
- Z04 portão: E26 + E27; Ren ajuda fora da área de combate, sem barra de vida de escolta.
- B09 General das Bandeiras: cavaleiro de armadura verde-escura, espada e estandarte; avanço, corte vertical, ordem que convoca uma E25. Etapa 2 perde estandarte e acelera combos, nunca encadeia sem recuperação.
- C18 Horizonte era escondido no memorial, não no palácio. Hana deixou sua assinatura. Kage reúne 3/3 Corações sem fundi-los. Nami: “Unidos em propósito. Separados em essência.” Libera P09 Modo Tempestade, W05 e núcleo. Ato III termina.

### F10 — A cidadela de cobre (45–60 min)
**Objetivo:** desativar último pilar e libertar sobreviventes. Muralhas enormes, telhados, correntes, forjas militares e luz âmbar.
- C19 Ren organiza retirada; Kage entra por portão de manutenção.
- Z01 muralha: E28 + E14; escalada por pedras encaixadas e corrida no telhado; E11 no trecho superior.
- Z02 caserna: E25 + E28, abre duas celas por interação. Desvio R10 (chave da prisão palaciana, registro simbólico, porta principal não depende dela).
- Z03 guindaste: E13 + E28, contrapeso movimenta escada suspensa; checkpoint no corpo de guarda.
- Z04 pilar: E24 + E28. Interrompe alimentação após vitória e posiciona os sobreviventes no caminho seguro.
- B10 Comandante de Cobre: armadura mecânica compacta e duas lâminas, aparos, corrida, golpes atrasados; etapa 2 ativa placas elétricas sinalizadas, exige esquiva em vez de troca cega de golpes.
- C20 quatro pilares desligados; o céu clareia parcialmente. Mei: “Agora resta o que ele guardou para si.” Libera P10 Ruptura Celeste, núcleo, W06. Rota ao palácio.

### F11 — O palácio das máscaras (45–60 min)
**Objetivo:** encontrar Hana e a passagem para o Eclipse. Salões de laca preta, vitrais, corredores espelhados, jardins de lua.
- C21 Shuren por projeção: “Você merece um mundo em que a culpa não exista.” Kage: “Um mundo sem lembrança não é um mundo melhor.”
- Z01 jardim: E22 + E07; caminho de pedras e pequenas escadas, luz dos espelhos orienta rota.
- Z02 salão: E23 + E27 + E02 em ondas; espelhos mostram memórias, nunca invertem controles. Desvio R11 (última mensagem de Hana).
- Z03 prisão: E28 + E24; Kage abre cela. C22 Hana: “Eu posso abrir a saída. Você precisa escolher o que fazer com a energia.” Checkpoint. Hana segue por acesso seguro e chega ao altar por outra rota.
- Z04 galeria de espelhos: E09 + E26; combate de síntese, sem novos tutoriais.
- B11 Reflexo do Guardião: cópia distorcida de Kage com faixa preta, eletricidade violeta. Imita três habilidades já aprendidas; marca cada antes de usar. Etapa 2 reação de contra-ataque se jogador repetir três ataques iguais; pode ser vencido com variedade ou esquiva.
- C23 Kage destrói espelho, não a lembrança. Libera aprimoramento de P09 (duração ampliada), núcleo. Hana abre passagem ao altar.

### F12 — O último trovão (50–70 min)
**Objetivo:** impedir Shuren e selar a fenda. Palácio suspenso sobre rocha, céu em espiral, fragmentos arquitetônicos sustentados pelo chão ou pontes físicas.
- C24 Kage e Hana chegam ao limiar; Nami revela ser a centelha coletiva dos guardiões. Hana prepara três receptáculos físicos.
- Z01 ponte: E25 + E23, atravessa pedras caídas e corrimões. Z02 antecâmara: E28 + E26, depois E24 + E27; ponto de descanso final e ajuste de dificuldade.
- Z03 rota opcional: pequeno corredor de muralha, E22, R12 (juramento de todos os guardiões); retorna ao altar. Não há coletável obrigatório para vencer.
- Z04 altar: diálogo. Shuren: “Eu só queria que ninguém mais desaparecesse.” Kage: “Você os apagou para não perdê-los.” Hana: “Coloque os Corações de volta. Eu mantenho a fenda aberta.”
- B12 Shuren/Eclipse: fase 1 duelo humano com espada pesada e aparos; fase 2 entidade cobre armadura, lança linhas de energia e chama ondas de sombra; fase 3 três receptáculos se acendem em sequência após janelas de dano; jogador interage com os três, sem QTE obrigatório. Hana ativa o selo. Última janela de ataque é golpe normal assistido pela câmera.
- C25 resolução: Shuren recupera consciência por instante, “Lembre-se de mim como fui. Não como eu quis ser.” Escolha explicitada em interface antes da cena.
- Final A — Guardião: Kage distribui energia nos selos, perde grande parte dos poderes narrativamente, sobrevive. Hana ajuda a organizar nova guarda. Sol no horizonte. Jogabilidade pós-créditos mantém habilidades como modo treino não canônico.
- Final B — Centelha: se jogador escolhe derramar energia guardada no próprio corpo, Kage se torna luz e sela o Vazio. Hana e Taro restauram memorial. Cena final: pequena faísca acende a lâmina sob o sol. O jogo permite carregar checkpoint pré-chefe para ver outro final. Ambos sempre disponíveis; coletáveis expandem epílogo, nunca exigidos.
- C26 epílogo A ou B, C27 créditos puláveis + estatísticas + seletor de capítulo. Modo Novo Jogo+ opcional só depois de validar campanha base.

## 5. Bestiário (28 arquétipos regulares)

Cada inimigo tem animações de locomoção, ataque(s), aviso de ataque, ferimento, atordoamento e derrota; modelos voadores têm sobrevoo em vez de corrida. “Janela” é a recuperação; todos devem funcionar sem som, com sinal visual. Aparência não deve confundí-los entre si.

| ID | Nome e design | Comportamento / ameaça | Contrajogo |
|---|---|---|---|
| E01 | Errante de Cinza: humanoide leve, tecido carvão | aproxima, corte curto | aparo/esquiva |
| E02 | Vigia de Papel: máscara de papel, arco curto | dispara linha anunciada | salto ou aproximação |
| E03 | Barrigudo de Carvão: carapaça volumosa, clava | lento, pancada pesada | passar atrás |
| E04 | Fera de Raiz: quadrúpede de madeira e musgo | salto em arco | esquiva lateral |
| E05 | Tecelã de Névoa: pernas finas, fios | projétil retardador | destruir fio ou desviar |
| E06 | Sapo de Jade: anfíbio grande cristalino | língua reta, salto | sair da linha |
| E07 | Acólito Rachado: túnica areia, espada curva | aparo simples, corte | pesado ou aparar |
| E08 | Escudo do Templo: placa branca, escudo circular | bloqueia frente, investida | flanco/ruptura |
| E09 | Escriba Vazio: máscara retangular, talismãs | orbe telegrafado | interromper conjuração |
| E10 | Caçador de Corda: capa ocre, foice | lança gancho curto | esquiva na marca |
| E11 | Corvo de Ferro: pássaro metálico | rasante anunciada | golpe aéreo/aparo |
| E12 | Bruto do Cânion: rocha laranja, punhos | soco duplo, onda baixa | janela após segundo |
| E13 | Operário Ferrugento: autômato pequeno tenaz | golpe de tenaz | aparo |
| E14 | Martelo de Cobre: autômato robusto | golpe de ruptura | esquiva e pesado |
| E15 | Caldeireiro: mochila de vapor | cone de vapor marcado | flanco |
| E16 | Náufrago de Lodo: humanoide com algas | agarrão breve | esquiva |
| E17 | Caranguejo de Âncora: casco azul, pinças | pinça e recuo | atacar lateral |
| E18 | Cantora de Sal: silhueta alongada, coral | onda sonora visível | salto ou interrupção |
| E19 | Lobo de Geada: quadrúpede branco | investida em dupla cadência | esperar segundo |
| E20 | Peregrino de Gelo: cajado e casaco azul | lança estilhaço em arco | esquivar |
| E21 | Cristal Vivo: corpo baixo facetado | encosta e explode, sem morte instantânea | distância, golpe remoto |
| E22 | Custódio Astral: armadura fina índigo | corte e pequeno teleporte | observar brilho de chegada |
| E23 | Lente Errante: esfera mecânica flutuante | feixe de trajetória fixa | passar fora do eixo |
| E24 | Sentinela Orbital: anéis e núcleo pesado | círculos de energia | interromper núcleo |
| E25 | Soldado Sem Nome: armadura verde, lança | duas estocadas | aparar segunda |
| E26 | Porta-Estandarte: bandeira roxa, escudo | buff visível de aliados | prioridade de alvo |
| E27 | Cavaleiro de Bruma: capa cinza, espada longa | corrida e corte | desviar e punir |
| E28 | Guarda de Cobre: placas quadradas vinho, alabarda | sequência de três | aparar/esquivar final |

Composição de encontros: 1–4 inimigos simultâneos em geral; máximo 5 na dificuldade alta, sem misturar mais de três arquétipos no mesmo espaço. Ataques perigosos escalonados por diretor de combate. Sem dano fora da tela: inimigos à distância aguardam entrada na área legível. Tabela de chefes: B01–B12 descritos integralmente nas fases; objetivo comum: evitar ataque inevitável, recuperação identificável, checkpoint imediatamente antes, sem perder progresso por tentativa.

## 6. Armas, habilidades e controles

| ID | Arma | Perfil | Aquisição |
|---|---|---|---|
| W01 | Lâmina do Retorno | equilibrada, aço azulado | F01 |
| W02 | Fio do Pulso | katana leve, cobre e azul; combo longo | F03 |
| W03 | Dente de Cobre | lâmina larga, mais ruptura, menor velocidade | F05 |
| W04 | Maré Cortante | duas lâminas curtas, ataque próximo veloz | F06 |
| W05 | Juramento | nodachi longa, alcance, recuperação maior | F09 |
| W06 | Horizonte | katana de liga branca, equilibrada, bônus a poderes | F10 |

Sem arma obrigatória para progresso. Todas evoluem em três níveis com núcleos recebidos dos chefes; distribuir 12 núcleos, custo 1/2 por aprimoramento, possibilidade de realocar sem custo no abrigo. Armadura visual base fixa; versões são I (desgastada), II (restaurada F03), III (energizada apenas em P09). Nenhuma compra real.

| ID | Poder | Efeito e custo de energia (0–100) |
|---|---|---|
| P01 | Corte Relâmpago | arco horizontal curto; 15 |
| P02 | Passo de Faísca | avanço invulnerável breve; fora de combate gratuito, 8 em combate |
| P03 | Corrente Voltaica | salta entre até 3 alvos próximos; 25 |
| P04 | Queda do Trovão | mergulho aéreo, área pequena; 20 |
| P05 | Guarda Tempestuosa | escudo breve, aparo perfeito restaura 10; 10 |
| P06 | Lâmina de Pulso | energiza a arma por 8 s; 25 |
| P07 | Ascensão | impulso vertical fora de combate gratuito, ataque aéreo 15 |
| P08 | Prisão de Raios | imobiliza regulares por 2 s, chefes só sofrem dano/ruptura; 30 |
| P09 | Modo Tempestade | transformação de 10 s (13 s F11), 50 energia + medidor cheio |
| P10 | Ruptura Celeste | raio vertical em área sinalizada, forte ruptura; 40 |

Ataque leve de 3 cortes, pesado carregável, lançador, 2 cortes aéreos, mergulho, esquiva no chão/ar, aparo, bloqueio com desgaste, sprint, salto, agarrar beirada, subir/descer escadas, interação, cura, escolher 4 poderes equipados e transformação. Cancelamento de recuperação para esquiva/aparo após janela inicial; penalidade de repetir golpes no estilo, não no dano base. Janela de input buffer alvo 100–150 ms. Ações remapeáveis, controles adaptáveis. Teclado inicial A/D mover, W/S escada, espaço salto, mouse esquerdo ataque leve, direito pesado, Shift esquiva, Ctrl guarda, E interação, Q cura, 1–4 poder, R transformação, Esc pausa. Gamepad: direcional/analógico, A salto, X leve, Y pesado, B esquiva, LB guarda, RB interação, LT+ABXY poderes, RT transformação, D-pad cima cura. Não exigir combinações complexas na acessibilidade.

Vida 100 inicial; cura 3 cargas por checkpoint, 35 HP cada, recuperação interrompível mas opção acessível. Energia regenera por combate (+5 leve, +10 aparo perfeito) e fora dele até 25 após intervalo; medidor de estilo cresce com variedade e defesa. Checkpoint restaura vida, energia e cargas. Morrer retorna ao checkpoint; não perde itens permanentes, pode reaprender luta. Sem temporizador de fase. Estatísticas de estilo C/B/A/S opcionais (variedade, dano evitado, fluidez), jamais bloqueiam história. Dificuldades narrativa, normal e mestre; modo narrativa com aviso mais longo, dano menor e opcional auto-aparo. Chefes não mudam enredo.

## 7. Exploração, recompensa e estado

- Abrigo A01 viaja entre fases por transição narrativa; Mei (forja), Nami (treino), mural (diário), Taro (conversa). Atalhos temporários levam de volta à rota; não é hub com liberdade total de mapa.
- 12 Registros (R01–R12), um por fase, descritos na campanha; diário mostra texto curto após interação. 12 núcleos obrigatórios; três Corações, quatro pilares, flags de Hana e final. Nenhum ponto coletável invisível.
- Textos dos registros: R01 “Evacuamos a margem. O sino é o último aviso.” R02 “A guarda seguirá o rio. Contem todos os que voltarem.” R03 “Três Corações, três selos. Nunca um único receptáculo.” R04 “Retirem os sinos antes de interromper a drenagem.” R05 “O desenho da válvula foi copiado sem autorização.” R06 “Última travessia: famílias da margem norte.” R07 “Kage, não existe promessa que justifique retirar a escolha de alguém.” R08 “A rede converge para quatro pilares. O céu é o espelho.” R09 “O general nos ordenou manter a máquina ligada.” R10 “Entrada da prisão: corredor de serviço, além dos espelhos.” R11 “Estarei onde a última luz alcança. Não venha sozinho.” R12 “Guardamos a vida, a memória e o horizonte; nenhum deles pertence a um homem.”
- Progressão de fases por checkpoint final. Seletor de capítulo após concluir capítulo; voltar preserva colecionáveis, não altera sequência principal. Salvar automático ao checkpoint/registro, slot manual no abrigo, indicador de gravação. Três slots, opção continuar, novo jogo, confirmação ao sobrescrever. Escolha de final gravada separadamente e permite revisita.
- Tutorial contextual: pausa opcional, instrução só na primeira situação, lista de dicas no diário. Nenhum passo bloqueia quem já realizou a ação.
- Interativos: escadas, rampas, beiradas, portas, alavancas, válvulas, mural, forja, colecionável, selo, cela, receptáculo. Cada objeto indica ação, posição segura e estado mudado visualmente.

## 8. Arte e linguagem visual

Perspectiva lateral ortográfica com leve visada para superfícies superiores em fundos, **sem inclinar o plano de colisão**. Herói de perfil virado à direita por padrão, esquerda via espelhamento quando possível; se cicatriz e mão marcada exigirem anatomia correta, renderizar a outra direção a partir do mesmo turnaround. Altura do herói no quadro de gameplay: cerca de 160–190 px em 1080p; resolução alvo 1920×1080, arte fonte maior (personagem 1024 px ou rig 3D renderizado em sequência 2D; cenários 3840×2160 ou painéis panorâmicos). Paleta: grafite #242934, índigo #263B60, cobre #B8794C, eletricidade ciano #5DE7FF, violeta #915CD6, âmbar #EDB965. Evitar visual infantil, blocos de plataforma, pixel art, estética plástica, textos gerados dentro da arte, UI desenhada, personagens no fundo de gameplay.

Parallax: céu 0.05, montanhas 0.18, arquitetura distante 0.35, fundo intermediário 0.65, terreno jogável 1.0, primeiro plano 1.12; valores testáveis. Primeiro plano não encobre o herói durante combate: transparência dinâmica. Luz de raios, tochas e reflexão são efeitos de engine; neblina leve, sem flashes de alto contraste em modo reduzido. Sombras de contato e textura de materiais dão peso. Separar colisor e arte (perfis suaves, sem quinas invisíveis). Câmera em zona morta horizontal, antecipa a direção, limites por zona, câmera de chefe abre panorama; sem shake obrigatório.

Animação: preferir rig 2D com meshes/deformação ou personagens 3D originais pré-renderizados ortograficamente para sprites 2D. ImageGen para conceitos, poses e elementos, não garante quadros idênticos. Animator prepara folhas de referência, rig, pivôs e eventos; não tratar imagens geradas como sprites finalizados automaticamente. Fundo panorâmico dividido em segmentos com junções e camadas sem sobreposição de colisão. Efeitos de energia em alpha real ou extração validada.

## 9. Cenas e áudio

C01–C27 constam na campanha. Cenas em motor de jogo (câmera + poses + áudio e legenda), ou ilustrações estáticas com panorâmica suave para menor custo. Tempo alvo 15–60 s cada salvo introdução/final 60–90 s; pular, pausar, repetir em galeria; sem bloquear conquistas. Bocas rigadas opcionais; falas acima são texto-base completo para as batidas narrativas (conversas de abrigo opcionais: Mei “Aço não cura culpa, mas protege mãos.” Taro “Quando o sol voltar, vou desenhar um mapa sem abrigos.” Hana pós F11 “Não carregue sozinho o que fizemos juntos.” Ren “Uma rota segura vale mais que uma vitória bonita.”). Adicionar apenas reações, esforços e instruções contextuais no refinamento.

Áudio original: trilha adaptativa em três camadas (exploração, combate, chefe), instrumentação de percussão de pele, cordas dedilhadas, flautas graves, texturas atmosféricas, sintetizador em tempestades. Nunca utilizar melodias de obras existentes. Música diminui em diálogos; loops com crossfade. Ambientes próprios por zona climática; som de passos por superfície; espada, aparo, esquiva, raio, telegráfo, impacto, cura, interface, inimigos e chefes com sinais distintos. Legendas e avisos visuais acompanham toda informação de som necessária. Arquivo de produção define entregas.

## 10. Escopo e limites

O roteiro contempla a campanha inteira definida, mas não substitui level design em engine, arte final, testes ou decisões de plataforma. Cada fase tem 4 zonas principais, um desvio e um chefe; 48 zonas jogáveis, 12 chefes com múltiplas etapas, 28 inimigos regulares e 12 registros. Estimativa de campanha inclui treino, exploração e tentativas; soma dos tempos da rota principal ≈8–11 h, com variação por habilidade. O catálogo de prompts descreve os materiais visuais planejados. Produzir primeiro uma vertical slice F01 (quatro zonas, B01, HUD, cenário, animação e controles), testar e só então escalar para as demais fases.
