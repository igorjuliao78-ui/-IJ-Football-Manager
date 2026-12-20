# Game Design — IJ Football Manager

## Loop principal
Planejar semana → treinar → escalar → negociar → preparar tática → acompanhar simulação → analisar relatório → receber premiação → evoluir elenco/infraestrutura.

## Progressão
- Divisão 4: clube recém-profissional, elenco OVR 52–65.
- Divisão 3: orçamento e exigência maiores.
- Divisão 2: disputa por acesso e atletas melhores.
- Divisão 1: elite, competições nacionais e objetivos de temporada.

## Partida
- Simulação server-authoritative em tempo de jogo acelerado.
- O treinador pode alterar formação, mentalidade, pressão, linha defensiva e substituições.
- A simulação usa atributos técnicos/físicos/mentais, condição, moral, entrosamento, mando e compatibilidade tática.
- Eventos devem ser enviados ao vivo por Socket.IO e salvos no banco ao fim da partida.

## Multiplayer
- Ligas públicas: matchmaking automático em divisões.
- Ligas privadas: código de convite e calendário isolado.
- Transferências entre clubes de jogadores reais, com janela e orçamento.
- Anti-abuso: validação server-side, limite de ações, histórico financeiro imutável e idempotência nas ordens.

## Princípios de equilíbrio
- Não vender vantagem competitiva direta.
- Progressão por desempenho e gestão, com limites para inflação econômica.
- Sorteio de eventos controlado e explicável; evitar resultados puramente aleatórios.
- Separar partidas ranqueadas, amistosos e ligas privadas.
