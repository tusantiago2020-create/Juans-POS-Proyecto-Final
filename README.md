# Juan'S POS — Proyecto Final

Curso Integrador I: Sistemas Software · Minimarket Familiar Juan'S

Aplicación web de gestión de ventas, inventario, Kardex, clientes y fiado, abonos, alertas y reportes. Backend Java 17 / Spring Boot 3.5.8, Spring Data JPA, Spring Security, interfaz HTML/CSS/JavaScript, Maven y H2 persistente. Existe un perfil alternativo MySQL.

## Instalación y despliegue local

Requisitos: JDK 17 o superior, Maven 3.9+, navegador y conexión a Internet para descargar dependencias y consultar documentos.

1. Si actualizas una instalación existente, detén el servidor y conserva una copia completa de la carpeta `datos`. Copia los archivos de este paquete a la raíz existente (donde está `pom.xml`), combinando carpetas. No borres `datos`.
2. Ejecuta `mvn clean verify` (o `scripts/COMPILAR-PROYECTO.bat`). No continúes si falla. El JAR esperado es `target/juans-pos-1.0.0.jar`.
3. Desde la raíz ejecuta `java -jar target/juans-pos-1.0.0.jar` o abre `scripts/INICIAR-JUANS-POS.bat`. También es posible usar `mvn spring-boot:run`.
4. Abre http://localhost:8080 e inicia sesión con tus credenciales locales existentes. Para una instalación nueva, el perfil H2 inicializa cuentas de demostración; configura contraseñas propias antes del primer arranque mediante `JUANS_ADMIN_PASSWORD` y `JUANS_VENDEDOR_PASSWORD`. Las cuentas ya creadas no cambian con estas variables. No uses credenciales iniciales para un servicio público.
5. Configura `SUNAT_API_TOKEN` como variable de entorno privada si vas a usar Decolecta. No incluyas su valor en archivos, capturas ni GitHub. Las consultas de DNI requieren autorización del cliente. No es una conexión directa institucional con RENIEC/SUNAT.

Por defecto el servidor escucha en `127.0.0.1:8080` y guarda datos en `datos/juans.mv.db`. `PORT` y `BIND_ADDRESS` permiten configurar el servidor. El entorno actual es local HTTP; para publicar requiere HTTPS, cookie segura (`COOKIE_SECURE=true`), credenciales fuertes, revisión de exposición y acceso a datos. GitHub almacena código, no aloja el servidor Spring Boot.

El perfil `mysql` requiere crear la base de datos, configurar `DB_HOST`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` y usar `--spring.profiles.active=mysql`. El respaldo integrado de esta entrega corresponde a H2 persistente; MySQL necesita una estrategia separada con herramientas propias (`mysqldump`, restauración y programación de tareas), no validada aquí.

## Monitoreo y mantenimiento

Los módulos **Monitoreo** y **Mantenimiento** se reservan al rol ADMIN. Actuator expone únicamente `health` y `metrics` con autenticación administrativa. El panel utiliza lecturas de salud, métricas Micrometer y JVM. La consulta se actualiza cada 15 segundos mientras está abierta. Los logs JSON se escriben en `logs/juans-pos.log`; se rotan por día o tamaño y se conservan hasta 30 días, sujetos al límite total de 200 MB.

Las tareas programadas utilizan la zona America/Lima. La revisión de inventario se ejecuta a las 08:00 y los respaldos H2 a las 23:00. El servidor debe estar encendido. La copia H2 usa `BACKUP TO`, comprueba el archivo y su CRC antes de publicarlo, y elimina copias gestionadas de más de 30 días tras un respaldo satisfactorio. El administrador también puede generar un respaldo bajo demanda. Los respaldos están en `backups/`, no en GitHub. Resguárdalos con permisos restrictivos y una copia externa protegida. No contiene cifrado de respaldo propio.

Consulta [PLAN-OPERACION-Y-PRUEBAS.md](PLAN-OPERACION-Y-PRUEBAS.md) para los procedimientos, indicadores, criterios y evidencias.

## Control de versiones

Repositorio: https://github.com/tusantiago2020-create/Juans-POS-Proyecto-Final

Subir `src`, `scripts`, `pruebas`, `pom.xml`, `.gitignore`, README y el plan. Excluir `datos`, `target`, `logs`, `backups`, credenciales y archivos de entorno. Si se usa la interfaz web, cargar desde la raíz del repositorio, sin duplicar carpetas.
