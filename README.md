# Duck Target

Prototipo Android/libGDX de tiro ao alvo arcade. O jogador controla uma mira com joystick virtual, dispara com botao dedicado e tenta acertar nos patos sem atingir aves protegidas.

## Como jogar

- Usa o joystick do lado esquerdo para mover a mira.
- Toca no botao vermelho do lado direito para disparar.
- Acerta nos patos para ganhar pontos.
- Evita atingir cegonhas e andorinhas: elas retiram pontos.
- A dificuldade sobe gradualmente durante os primeiros 120 segundos.
- A ronda dura 180 segundos.

## Modulos

- `core`: logica e desenho do jogo em libGDX.
- `android`: launcher Android e APK.
- `desktop`: launcher para testar no PC.

## Comandos uteis

```powershell
.\gradlew.bat desktop:run
.\gradlew.bat android:assembleDebug
```
