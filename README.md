# Controller Adjuster
## APK atualizado
[Baixar ControllerAdjuster.apk](https://raw.githubusercontent.com/matheus0098855/controller-adjuster-/main/downloads/ControllerAdjuster.apk)

## Gerar o APK (grátis)
1. Crie um repositório no GitHub e envie o CONTEÚDO desta pasta (inclusive `.github`).
2. Aba Actions > APK > aguarde e baixe `ControllerAdjuster-apk`.
Alternativa: abrir no Android Studio > Build > Build APK.
## Toque global
Configurações > Acessibilidade > Controller Adjuster. No Android 13+, se aparecer bloqueado: Informações do app > ⋮ > Permitir configurações restritas.
## Analógico para WASD (global, via Shizuku)
1. Instale o Shizuku e inicie-o (Depuração sem fio no Android 11+, ou ADB pelo PC). Após reiniciar o celular, inicie de novo.
2. No app: Analógico para WASD > Iniciar global > permita.
3. Ao trocar de perfil, toque em Iniciar global de novo.
- O jogo continua recebendo o analógico original além das teclas (o controle não é bloqueado).
- O jogo precisa aceitar teclado. Anti-cheat pode proibir.
- Xiaomi e similares podem exigir "Depuração USB (configurações de segurança)".
- Usa o primeiro controle encontrado, eixos ABS_X/ABS_Y. API interna do Android: pode mudar entre versões.
## Limitações
- Botão→botão e ajustes de analógico valem dentro deste app.
- Toque global é um toque curto; alguns apps podem bloqueá-lo.
- O WASD global usa o primeiro controle e o analógico esquerdo (ABS_X/ABS_Y). O controle original continua sendo enviado ao app.
- A latência exibida não inclui o atraso do controle, Bluetooth ou tela.
