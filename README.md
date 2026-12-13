# Controller Adjuster
## APK
[Baixar a versão mais recente](https://github.com/matheus0098855/controller-adjuster-/raw/refs/heads/main/downloads/ControllerAdjuster.apk)

## Gerar o APK (grátis)
1. Crie um repositório no GitHub e envie o CONTEÚDO desta pasta (inclusive `.github`).
2. Aba Actions > APK > aguarde e baixe `ControllerAdjuster-apk`.
Alternativa: abrir no Android Studio > Build > Build APK.
## Usar em outros apps
1. Ative **Ativar toque global (Acessibilidade)** e habilite o Controller Adjuster em Configurações > Acessibilidade. No Android 13+, se aparecer bloqueado: Informações do app > ⋮ > Permitir configurações restritas.
2. Para remapear um botão do controle para outro botão/tecla em qualquer app, instale e inicie o [Shizuku](https://shizuku.rikka.app/download/), depois toque em **Configurar Shizuku** no app e conceda a permissão.
3. Configure os remapeamentos no perfil. O botão físico original é consumido e Shizuku envia um toque curto da tecla de destino. Alguns jogos e apps ignoram teclas injetadas ou podem não aceitar esse tipo de entrada.

O Shizuku pode ser iniciado sem root usando Depuração sem fio em Android 11+; em versões anteriores pode ser necessário um computador. Também funciona com Shizuku iniciado por root/Sui.
## Limitações
- Acessibilidade permite toque global em botões, inclusive para navegadores e outros apps. Apps seguros, jogos e telas protegidas podem bloquear gestos.
- O remapeamento global via Shizuku gera toques curtos de tecla; não mantém o botão pressionado. A saída global de analógicos e gatilhos como eixos não está implementada: o processamento dos analógicos continua funcionando somente enquanto o app está aberto.
- Remapeamento global contínuo de botões e eixos exigiria um driver/input virtual nativo com acesso root, suporte específico do kernel e testes por aparelho; Shizuku sozinho não fornece captura global de eixos.
- A latência exibida não inclui o atraso do controle, Bluetooth ou tela.
