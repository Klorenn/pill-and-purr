# Publicar Pill & Purr en Google Play

Requisitos consultados el 23 de diciembre de 2026 en la ayuda oficial de Google. Confírmalos en Play Console, porque cambian.

## 1. Antes de pagar nada
- [ ] **Derechos de los gatos.** Confirma quién hizo los GIF o con qué herramienta, y que permite uso comercial. Los gatos personalizados también salen de ellos.
- [ ] **Tipo de cuenta.** Google pide [cuenta de organización](https://support.google.com/googleplay/android-developer/answer/13634885) para «apps de salud, como las médicas». No nombra los recordatorios de medicinas, pero se declaran como función médica.
  - **Organización:** requiere empresa registrada y número D-U-N-S. No exige los 12 testers.
  - **Personal:** exige [12 testers durante 14 días](https://support.google.com/googleplay/android-developer/answer/14151465), y hay riesgo de rechazo por ser app de salud. Pregunta antes a soporte de Google Play.
- [x] **Cómo cobrar.** Decidido: gratis, con una compra única (`plus`).
- [ ] **Precio de Plus.** Lo eliges en Play Console; la app muestra el que pongas, en la moneda de cada país.
- [x] **Repositorio público.** Decidido: se queda público. El APK personal, con todo abierto, se puede descargar gratis.

## 2. Lo que haces tú
- [ ] Crear la cuenta en play.google.com/console: 25 USD una sola vez, documento de identidad y verificación. Google muestra al público algunos datos del desarrollador; revisa cuáles antes de aceptar.
- [ ] Crear el perfil de pagos, necesario para vender Plus.
- [ ] Completar nombre, correo y fecha en `privacidad.html` y publicarla en una dirección web abierta.
- [ ] Crear tu llave y el paquete: ejecuta `./herramientas/play.sh` desde la carpeta del proyecto. Guarda la contraseña y una copia de la llave fuera de esta Mac.

## 3. En Play Console
1. Crear app **gratuita** con los textos de `ficha.md` y las imágenes de `graficos/`, en los tres idiomas.
2. Llenar «Contenido de la app» con `declaraciones.md`.
3. Subir `play/Pill-and-Purr.aab` a **prueba interna**.
   - En los productos únicos, crear uno con el identificador exacto `plus`, no consumible, y activarlo.
   - Agregar tu cuenta como tester de licencias, para comprar sin que se cobre.
   - Probar: comprar, cerrar y abrir, desinstalar y restaurar, y cancelar un pago. **La compra aún no se ha probado con Google; solo se puede desde aquí.**
4. Pasarla a **prueba cerrada** e invitar con `testers.md`.
5. Pasados los 14 días, pedir acceso a producción. La revisión suele tardar 7 días o menos.

## Para tener en cuenta
- La versión de Google Play tendrá otra firma. Quien tenga el APK directo debe guardar una copia de seguridad, desinstalar, instalar desde Play y restaurar.
- Cada paquete nuevo necesita un `versionCode` mayor en `app/build.gradle.kts`.
- El identificador `app.gatito.pastillas` no se puede cambiar después de publicar.
