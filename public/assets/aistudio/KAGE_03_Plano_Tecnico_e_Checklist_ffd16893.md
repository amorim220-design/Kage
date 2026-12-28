# KAGE — O Último Trovão
## Plano técnico, áudio, implementação e checklist de produção

Documento 03 complementa o roteiro (01) e o catálogo visual (02). Não é código de jogo nem cronograma contratado. Plataforma, equipe, motor e orçamento ainda não foram definidos pelo usuário. Direção proposta: PC single-player, 60 FPS, 16:9 e teclado/gamepad; Godot 4.x ou Unity, a decidir após protótipo. Implementação inteiramente original; imagens de conceito não devem copiar jogos existentes.

## 1. Arquitetura do jogo

- Gameplay no plano X/Y com simulação física 2D e unidade mundial coerente; plano de arte lateral (parallax) independente da colisão. Para 2.5D: renderizar personagens 3D originais em sprite/rig 2D ou usar malhas 2D com normal maps. Escolher uma só abordagem de herói após comparar protótipos, não misturar sem padrão.
- Cena raiz: GameRoot (estado e carregamento), LevelRoot (terreno e zonas), Parallax, Actors, Effects, Camera, HUD, Dialogue, Audio, Save. Separar dados de configuração de lógica. Scene IDs F01–F12; checkpoints CP_Fxx_01 inicial e CP_Fxx_02 antes de chefe, adicionais em segmentos longos. Rotas opcionais por gatilhos de volta.
- Estados de personagem: idle, walk, run, jump, fall, land, climb, ledge, dash, attack, guard, parry, hitstun, knockdown, interact, dead, cinematic. Prioridade: morte > transição > dano > defesa/esquiva legal > ataque > locomoção. Ações em estado permitido, não empilhar invulnerabilidade. Entrada armazenada por até 120 ms, coyote time 100 ms, jump buffer 120 ms como ponto inicial.
- Inimigo: idle/patrol, alert, approach, telegraph, attack, recover, stagger, retreat, defeated. Chefes adicionam fase, transição, evento de arena, ponto vulnerável. Diretor de combate limita ataques simultâneos. Inimigos fora da tela não atacam com dano. Chefes ativados por gatilho de arena e reiniciados inteiros ao morrer.
- Hitbox define forma/duração/potência/direção; hurtbox independente do sprite. Só um acerto por alvo por evento salvo ataque multi-hit explicitado. Camadas de colisão jogador, chão, plataformas físicas, ataque amigável, inimigo, ataque inimigo, interativos e gatilhos. Não usar pixels transparentes como colisores.
- Carregamento por capítulos e zonas; liberar assets não utilizados e carregar próxima zona em segundo plano. Sem conexão obrigatória, sem anúncios, sem monetização. Nunca gravar durante estado inconsistente. Dados salvos com versão, backup e escrita atômica. 
- Estruturas: CharacterDef, WeaponDef, PowerDef, EnemyDef, BossDef, EncounterDef, ZoneDef, ChapterDef, CollectibleDef, CutsceneDef, SaveData, Settings. Cada uma tem identificador estável correspondente ao roteiro; não embutir texto em imagem.
- Eventos: damage_dealt, parry, dodge, power_used, encounter_completed, checkpoint_activated, collectible_found, core_obtained, pillar_disabled, boss_defeated, chapter_complete, finale_chosen, save_complete. Evitar dupla entrega de núcleos e registros após revisita.

## 2. Valores iniciais para protótipo (ajustáveis)

Unidade de referência: Kage = 1,75 unidade de altura. Corrida 7,5 unidades/s, caminhada 3,2, tempo para velocidade máxima 0,12 s, sprint 9,5, altura de salto ~2,1, dash 3,4 unidades em 0,20 s, recarga 0,40 s, invulnerabilidade de esquiva ~0,12 s, janela de aparo 0,14 s. Gravidade e aceleração ajustadas para leitura e pouso firme; degraus até 0,25 unidade podem ser tratados como rampa invisível. Rotas de salto sempre com folga de pelo menos 20% no alcance, checadas a partir do ponto de partida visível. Velocidade no gelo afeta apenas zonas anunciadas. 
- Ataques leves: dano 10/11/15, duração 0,28/0,30/0,38 s; pesados 25, duração 0,65 s; lançador 12, duração 0,45 s; aéreo 10/14; mergulho 20. Atributos por arma: W02 velocidade +15%, dano -10%; W03 dano +25%, velocidade -15%; W04 velocidade +25%, alcance -20%, dano -15%; W05 alcance +25%, velocidade -10%; W06 dano de poderes +10%. Upgrade I base, II +10% dano, III +20% total. Valores não acumulam crescimento exponencial.
- Cura 35 HP, três cargas, uso 0,75 s. Máximo 100 HP inicial. Energia e poderes conforme doc 01. Poderes com recarga de 0,5–5 s segundo efeito; P09 medidor enche após aproximadamente 20 ações variadas e tem cooldown de 20 s após fim; transformação não é invencibilidade.
- Aviso de ataque inimigo: simples 0,25–0,45 s, pesado 0,55–0,9 s; chefes 0,4–1,1 s. Recuperação 0,25–1,2 s. O tempo efetivo deve ser calibrado para 60 FPS e legibilidade, nunca mascarado por VFX.
- Dificuldade normal base. História: dano recebido ×0,65, janela de aparo ×1,5, avisos ×1,3, opção de recarga de cura após derrota. Mestre: dano recebido ×1,25, vida de inimigos ×1,10 e padrões alternativos sem ataques inevitáveis. Troca disponível em checkpoint sem punição narrativa.
- HP/dano base dos inimigos (normal, números provisórios; primeiro valor HP, segundo dano de ataque padrão): E01 35/8; E02 25/7; E03 75/16; E04 40/10; E05 35/8; E06 65/12; E07 55/10; E08 80/13; E09 45/11; E10 60/12; E11 35/9; E12 100/18; E13 65/11; E14 110/19; E15 55/13; E16 60/13; E17 85/15; E18 50/12; E19 70/14; E20 65/12; E21 55/16; E22 80/14; E23 45/13; E24 120/18; E25 85/15; E26 105/12; E27 110/17; E28 130/20.
- Chefes HP total base B01 350; B02 450; B03 550; B04 650; B05 750; B06 850; B07 950; B08 1050; B09 1150; B10 1250; B11 1350; B12 1600. Mudanças de fase 50% nos chefes de 2 etapas; B12 a 65% e 25%, última etapa exige três interações e golpe final. Ajustar HP para que a luta comum não seja esponja de dano: meta 2–4 min para B01–03 e 3–6 min B04–12 em primeira vitória, não contando reinícios. Ataque de chefe 12–25, grande impacto 25–35 somente com aviso inequívoco.
- Critérios de ação: tempo entre comando e início de resposta alvo <100 ms a 60 FPS, sem glitches de penetração no dash; troca de direção rápida; congelamento de impacto 25–60 ms opcional; camera shake baixo e desligável. Meta de 60 FPS estáveis no hardware-alvo definido na pré-produção; medir p95/p99 e eliminar gargalos antes de entregar.

## 3. Produção de imagens e animações

| Grupo | Volume definido | Aceite |
|---|---|---|
| H01–H08 e 3 estados | 11 fichas | identidade e escala coerentes |
| E01–E28 | 28 fichas | silhuetas e armas legíveis |
| B01–B12 + B12-V03 | 13 fichas | etapas, pontos vulneráveis e ataques |
| F/Z | 48 conceitos panorâmicos | percurso natural contínuo |
| F/L | 72 prompts reutilizáveis em 48 zonas = até 288 camadas finais | mesma perspectiva e encaixe |
| O e R | 52 prompts de objetos/registros | estado inicial e alterado, colisores separados |
| W | 6 fichas | perfis e mãos coerentes |
| P e VFX | 41 prompts | início/pico/dissipação legíveis |
| C | 28 prompts (final A/B) | continuidade de figurino e ambiente |
| UI + M | 27 prompts | sem texto gerado, contraste e recortes |
| AN | 59 prompts | poses de referência e rig correto |

Para mapas de material: a partir de textura albedo limpa, gerar e revisar normal/roughness/occlusion com ferramenta 2D ou de materiais; não usar luz direcional já pintada como valor físico sem compensação. Exportar texturas tileáveis, testar em repetição 3×3. Arquivos PNG/WebP lossless para transparência conforme engine; fontes em formatos editáveis PSD/KRA/BLEND ou equivalente; VFX em atlas com padding; áudio WAV 48 kHz fonte, OGG/formatos de runtime conforme plataforma. Guardar licenças e proveniência de fontes, imagens, sons e ferramentas. 
- Sprite source com resolução suficiente para 2× escala de jogo; pivô no chão central, linha-base comum, quadros com caixa constante e sem recorte de arma. Partículas sem sombra embutida. Região útil, alpha e junções avaliados manualmente. Atlas segmentado por capítulo, compressão testada.
- Animações alvo: idle 12–16 quadros a 12–16 fps (ou rig contínuo); corrida 12–16 poses, reprodução coerente com velocidade; ataque leve 8–12 poses por golpe; pesado 12–20; parry 6–8; dash 6–8; salto/queda/pouso 6–12 cada; escadas 8–12; interação 6–16; ferimento 4–8; morte 12–24. Rig e física rodam em 60 Hz, não confundir taxa de pose com resposta de controle. Eventos hit_start/hit_end, footstep, cancel_open, invuln_start/end e anim_complete. Variações de armas usam mesma origem de mão, W04 duas mãos, W05 animação de alcance própria. Inimigos: mínimo idle, deslocamento, aviso, ataque, recuperação, dano, atordoado e derrota; chefes incluem conjuração, transformação, invocação e rompimento específicos.
- A passagem entre segmentos repete altura da linha de piso, usa sobreposição de 200–400 px em fundos e transição suave de luz. O terreno jogável usa arte modular contínua com perfil de colisão definido manualmente; confirmar rampas, escadas, beiradas e portas são atravessáveis e sem softlock.

## 4. Áudio: brief e prompts textuais de produção

Som original; não pedir cópia de música existente. Estas são especificações para geração/composição futura, não áudio já produzido. Produzir loops com transições limpas, testar em loop real, controlar volume e evitar saturação. Um arquivo por stem (ambiente, percussão, tensão), introdução e final opcionais, sincronizados em andamento. 
- MUS01 Menu: peça instrumental lenta, flauta grave, cordas espaçadas e textura de chuva, tensão contida que evolui para esperança; loop de 60–90 s.
- MUS02 F01: instrumentos discretos de madeira e drones, atmosfera de aldeia vazia, 75 BPM; exploração baixa, pulsação de combate.
- MUS03 F02: cordas dedilhadas irregulares, percussão orgânica leve, névoa sonora, 95 BPM.
- MUS04 F03: bronze ressonante, flauta grave, percussão ritual crescente, 100 BPM.
- MUS05 F04: sopros texturizados e tambores secos, sensação de vento, 115 BPM.
- MUS06 F05: metais percussivos originais, ritmo mecânico, batidas de 120 BPM sem soar industrial moderno.
- MUS07 F06: ressonância de água e cordas tensas, ritmo ondulante 95 BPM.
- MUS08 F07: atmosfera fria, notas espaçadas, percussão quase ausente na exploração, 85 BPM.
- MUS09 F08: harmônicos de vidro, textura astral, pulsação 110 BPM.
- MUS10 F09: tambores graves distantes, cordas melancólicas, 105 BPM.
- MUS11 F10: percussão de cobre, cordas rápidas tensas, 125 BPM.
- MUS12 F11: ecos contidos, motivo original fragmentado, 105 BPM.
- MUS13 F12: progressão da tensão para resolução, percussão e cordas amplas, 130 BPM, final em silêncio e vento.
- MUS14–25 chefes B01–B12 respectivamente: variações originais de tensão crescente: impacto de sino grave; percussão de madeira rápida; duelo ritual de bronze; metais agudos e vento; pulsação industrial; cordas aquáticas; ostinato frio e espaçado; vidro e ritmo irregular; tambor marcial sombrio; metal sincopado; duelo rápido com ecos; três etapas de motivo humano, corrupção e resolução. 3 camadas por faixa, sem mudança de BPM dentro de cada loop.
- MUS26 Final Guardião: cordas claras, flauta suave, percussão mínima e sensação de reconstrução. MUS27 Final Centelha: piano/cordas esparsas e resolução serena. MUS28 Créditos: peça instrumental original elegíaca com desfecho esperançoso, 2–3 min; opção de pular.

### Ambiências em loop (cada prompt separado)
AMB01 chuva em telhado de madeira, vento suave, sino distante não rítmico; AMB02 folhas úmidas e riacho; AMB03 vento em colunas e lanternas; AMB04 vento de cânion e cordas; AMB05 vapor, motor lento e metal vibrando; AMB06 água contra cais e cordame; AMB07 vento de neve e gelo crepitando; AMB08 mecanismo de latão e reverberação de pedra; AMB09 bandeiras, névoa e vento baixo; AMB10 corrente e máquinas distantes; AMB11 jardim silencioso com vento leve; AMB12 tempestade distante e ressonância de fenda. Cada loop 30–60 s, sem música, diálogos nem cliques de emenda. 

### Efeitos sonoros
Para todos, gerar 3 variações curtas sem música, silêncio de cauda adequado, mono quando localizado, volume consistente. Usar descrição específica:
S01 passos em madeira; S02 pedra; S03 terra; S04 água rasa; S05 neve; S06 metal; S07 corrida em terra; S08 salto e esforço; S09 pouso leve; S10 pouso forte; S11 escada; S12 beirada; S13 dash elétrico; S14 corte leve; S15 corte pesado; S16 corte aéreo; S17 aparo preciso metálico; S18 bloqueio abafado; S19 ruptura de placa; S20 impacto em madeira; S21 impacto em pedra; S22 impacto em criatura sem gore; S23 energia elétrica curta; S24 corrente de raios; S25 raio descendente; S26 aura energizada loop; S27 prisão elétrica; S28 transformação crescente; S29 ruptura celeste; S30 inimigo detecta; S31 dano do inimigo; S32 derrota em cinza; S33 alerta de ataque grave; S34 alerta de projétil agudo; S35 alavanca; S36 válvula; S37 porta; S38 grade; S39 ponte rangendo; S40 caixa quebrando; S41 núcleo coletado; S42 registro coletado; S43 checkpoint ativado; S44 frasco de cura; S45 cursor UI; S46 confirmação; S47 cancelamento; S48 erro de ação; S49 upgrade; S50 Coração recuperado; S51 pilar apagado; S52 selo fechado; S53 sino; S54 vapor; S55 teleporte inimigo; S56 gelo quebrando; S57 disparo de arco; S58 onda de som; S59 invocação; S60 encerramento de arena; S61 buff de estandarte; S62 lente alinhada.
 
Complementos: para cada E01–E28, produzir som de alerta, ataque principal, recuperação, dano e derrota por anatomia (conforme bestiário); para B01–B12, som de aviso de cada ataque, impacto, fase nova, vulnerabilidade e derrota, sem usar o mesmo timbre de aviso para ataques distintos. Sons corporais opcionais sem falas. Vozes H01–H08: gravar todas as falas do doc 01 e esforço de ação, testar pronúncia dos nomes; elenco humano autorizado ou voz sintética licenciada e original. Legendas textuais PT-BR, preparar chave para EN, sem copiar voz de pessoa real.

## 5. Marco de produção e ordem de execução

| Marco | Entregas | Critério para avançar |
|---|---|---|
| M0 pré-produção | escolher engine, plataforma, hardware alvo, pipeline e identidade H01 | testar câmera, rig/sprites e terreno |
| M1 protótipo | corrida, salto, escada, dash, três ataques, aparo, E01/E02 e HUD mínimo | controle e combate responsivos |
| M2 vertical slice | F01 íntegra, B01, checkpoint, arte e áudio final de amostra | jogar do menu até completar sem bloqueios |
| M3 ato I | F02/F03, poderes, primeiro Coração, diário e forja | progressão e save estáveis |
| M4 ato II | F04–F06, pilares, novos inimigos, cenário industrial/porto | testar interativos e rota alternativa |
| M5 ato III | F07–F09, três Corações, transformação | variedade, leitura e equilíbrio |
| M6 ato IV | F10–F12, Hana, final A/B e créditos | campanha inteira jogável |
| M7 alfa | todos os materiais no lugar, sem conteúdo ausente | todos os capítulos, dificuldade, save e menus |
| M8 beta | performance, acessibilidade, bugs, revisão textual e arte | testes completos e otimização |
| M9 release | builds, informações de plataforma, embalagem, instruções | instalação e campanha final validadas |

Priorizar recursos M1/M2. Não gerar 385 prompts antes de confirmar H01 e linguagem de cena; produzir em lotes de fase e manter aprovação. Dimensionamento de equipe e calendário após medir slice (tempo de arte por zona e inimigo, custo de animação, QA, integração). Não prometer duração fixa de desenvolvimento sem equipe e orçamento.

## 6. Checklist de aceitação por fase (aplicar F01–F12)

- [ ] Quatro zonas implementadas, caminho principal do início ao chefe; desvio opcional com Rxx e retorno.
- [ ] Entradas/saídas, duas ou mais áreas de checkpoint, colisores, terreno, escadas/rampas/beiradas, limites de câmera.
- [ ] Todos os encontros do roteiro com composição e posição legível; diretor de ataques; sem mortes inevitáveis.
- [ ] Arte de cada Z e camadas recortadas, materiais e luz, objetos interativos nos dois estados.
- [ ] Efeitos ambientais e áudio de superfície, eventos e transições.
- [ ] Chefe com todas as fases, sinalizações, janelas de dano, derrota e recompensa.
- [ ] Cenas e diálogos previstos, legendas, opção pular/repetir, salvamento da história.
- [ ] Núcleo de forja único, habilidade/arma quando prevista, registro opcional, Coração e pilar se aplicável.
- [ ] Testes de morte/recomeço em cada zona; salvar e carregar antes/depois de chefe e coleta.
- [ ] Testar em teclado, gamepad, dificuldade narrativa/normal/mestre, alto contraste e efeitos reduzidos.
- [ ] Performance, transparências, junções, inversão de direção, tela sem UI cortada.
- [ ] Validação de todas as rotas sem habilidade ainda não obtida; alternativa de travessia acessível.
- [ ] Sem links quebrados, falas erradas, textos de placeholder nem assets de terceiros não autorizados.

Rastreio de entrega:
| Fase | Chefe | Registro | Recompensa-chave | Estado |
|---|---|---|---|---|
| F01 | B01 | R01 | P01/W01 | especificado |
| F02 | B02 | R02 | P02 | especificado |
| F03 | B03 | R03 | Pulso, P03/W02 | especificado |
| F04 | B04 | R04 | P04 | especificado |
| F05 | B05 | R05 | pilar 1, P05/W03 | especificado |
| F06 | B06 | R06 | Memória, pilar 2, P06/W04 | especificado |
| F07 | B07 | R07 | P07 | especificado |
| F08 | B08 | R08 | pilar 3, P08 | especificado |
| F09 | B09 | R09 | Horizonte, P09/W05 | especificado |
| F10 | B10 | R10 | pilar 4, P10/W06 | especificado |
| F11 | B11 | R11 | Hana, melhoria P09 | especificado |
| F12 | B12 | R12 | final A/B, créditos | especificado |

## 7. QA global, interface e lançamento

- [ ] Novo jogo, continuar, três slots, confirmação de sobrescrita, modo pausa, tutorial, reconfiguração dos controles, retorno seguro ao menu.
- [ ] HUD com HP, energia, cura, poder, estado de transformação, indicadores úteis sem excesso, barras de chefe e etapa.
- [ ] Forja com seis armas, 3 níveis, núcleos reais e realocação; poderes, 4 slots e transformação.
- [ ] Seletor de capítulos, diário, galeria de cenas, estatísticas, ambos finais. Revisita não entrega recompensas duplicadas.
- [ ] Acessibilidade: remapeamento total, alternativas a segurar botões, legendas reguláveis, sinais em forma+cor, redução de flash, pause de cena, camera shake zero, contraste claro, assistência opcional; não usar sinais sonoros exclusivos.
- [ ] Leitura em 720p e 1080p, telas ultrawide com área segura ou letterbox, interface de controle consistente.
- [ ] Teste de limites: queda, empurrão contra parede, dash em escada, troca de arma antes de chefe, uso de poder sem energia, morte durante transição, pausa durante cutscene, desconexão de controle, interrupção de gravação, reinício de jogo, mudança de resolução.
- [ ] Teste de campanha integral nova em cada dificuldade, incluindo nenhum registro opcional, todos os registros e ambos finais. Verificar se C12 tem variante sem manifesto.
- [ ] Perfil de performance em cenários máximos com partículas e cinco adversários; carregamento, memória e estabilidade de 60 FPS, sem travamento.
- [ ] Revisar ausência de textos de terceiros, licenças comerciais de fontes/geradores/voz, créditos, descrição da loja, política de privacidade se houver coleta. Não coletar telemetria sem necessidade; opção opt-in se implementada.
- [ ] Exportar build de plataforma selecionada, testar instalação limpa, versionar release, incluir instruções de controle e requisitos mínimos medidos.

## 8. Convenções e critérios de encerramento
Estrutura recomendada: /art/source, /art/characters/H01, /art/enemies/E01, /art/bosses/B01, /art/levels/F01/Z01, /art/props, /art/ui, /art/vfx, /audio/music, /audio/ambience, /audio/sfx, /audio/voice/pt-BR, /data, /scenes, /scripts, /tests, /docs. Usar IDs; revisão por versão; assets aprovados e brutos não misturados. Exemplo F01_Z01_L04_v003.png. 
Definição de pronto: campanha completa do menu aos créditos com ambos finais, 12 capítulos, 28 arquétipos e 12 chefes funcionando, 48 zonas transitáveis, todas as habilidades e equipamentos, acessibilidade mínima, salvamento validado, arte e áudio coerentes; sem bugs bloqueadores. O projeto ainda está na fase de documentação. Os prompts devem ser executados e revisados; o software precisa ser construído e testado.
