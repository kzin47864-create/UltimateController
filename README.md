# Ultimate Controller

Projeto Android nativo experimental para transformar o celular em um controle Bluetooth HID.

## Compilar
O GitHub Actions executa `gradle assembleDebug` a cada push em `main` ou `master`. O APK fica nos artefatos da execução, com o nome `UltimateController-debug-apk`.

## Limitações importantes
- O aparelho precisa oferecer o perfil Bluetooth HID Device no firmware. Nem todo celular oferece esse perfil, mesmo tendo Android compatível.
- A TV precisa aceitar controles Bluetooth HID e o pareamento é feito nas configurações Bluetooth da TV.
- Esta versão é um protótipo inicial: layout básico e botões digitais. Wi-Fi, USB HID, perfis Xbox/PlayStation e editor de layout ainda não estão implementados.
- O funcionamento precisa ser testado no celular e na TV reais. Não há garantia de compatibilidade universal.
