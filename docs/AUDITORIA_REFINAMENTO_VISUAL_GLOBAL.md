# AUTOVEX 2.0 — Refinamento visual global

## Objetivo
Executar uma revisão visual transversal de todas as telas, priorizando legibilidade, hierarquia tipográfica, clareza dos valores, consistência dos ícones e equilíbrio dimensional, sem alterar regras de negócio.

## Escopo da auditoria
- Dashboard e abertura, veículo, combustível e abastecimentos.
- Deslocamentos, Trip Performance, telemetria OBD e histórico.
- Pedágios, manutenção, relatórios, gráficos e pesquisas.
- Backup, ADX, integridade, alertas, configurações e formulários.
- Navegação, cabeçalhos, diálogos, mensagens e componentes compartilhados.

## Critérios visuais
1. Textos informativos confortáveis de ler em telas compactas; evitar rótulos minúsculos e excesso de caixa alta.
2. Hierarquia clara entre título, descrição, rótulo, valor e unidade.
3. Valores numéricos, moedas, datas e unidades alinhados e sem cortes.
4. Ícones com tamanhos, traços, alinhamento e áreas de toque consistentes.
5. Espaçamentos, larguras, alturas e margens coerentes; sem conteúdo comprimido ou desperdício de espaço.
6. Contraste suficiente no tema escuro, inclusive em textos secundários e estados desabilitados.
7. Componentes adaptáveis à largura e à escala de fonte do Android, sem depender de dimensões rígidas frágeis.
8. Preservar a identidade Sport Dark Brushed Steel / fibra de carbono, sem reintroduzir vidro ou cristal.
9. Preservar animações aprovadas, acessibilidade, semântica, navegação e comportamento dos controles.

## Restrições de segurança funcional
- Não alterar cálculos, sensores, telemetria, GPS/ELM, persistência, Room, migrações, DataStore, WorkManager, backup ou formato ADX.
- Não remover dados, campos ou funcionalidades para acomodar o layout.
- Não substituir valores reais por estimativas nem mudar regras de negócio.
- Manter compatibilidade com Android 11/API 30 e priorizar o Moto E20 como referência de tela compacta.

## Método e validação
1. Mapear componentes compartilhados e telas por feature.
2. Corrigir primeiro tokens e componentes reutilizados, depois particularidades de cada tela.
3. Revisar truncamentos, sobreposições, rolagem, acessibilidade e escala de fonte.
4. Executar compilação e testes disponíveis; corrigir falhas introduzidas pela revisão.
5. Entregar APK de validação para inspeção visual no aparelho antes de qualquer merge.

## Estado
Documento inicial de escopo. A implementação será feita incrementalmente nesta branch, com a PR em rascunho até a validação.
