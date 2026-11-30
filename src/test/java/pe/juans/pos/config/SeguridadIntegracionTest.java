package pe.juans.pos.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:seguridad;MODE=MySQL;DB_CLOSE_DELAY=-1",
 "spring.jpa.hibernate.ddl-auto=create-drop","juans.demo.seed=false","juans.backup.cron=-","juans.alertas.cron=-","juans.sunat.token=","logging.file.name=target/test-security.log"})
@AutoConfigureMockMvc
class SeguridadIntegracionTest {
 @Autowired MockMvc mvc; @Autowired PasswordEncoder encoder;
 @Test void anonimoNoVeProductos() throws Exception {mvc.perform(get("/api/productos")).andExpect(status().is3xxRedirection());}
 @Test void vendedorNoVeActuator() throws Exception {mvc.perform(get("/actuator/health").with(user("vendedor").roles("VENDEDOR"))).andExpect(status().isForbidden());}
 @Test void vendedorNoVeMonitoreo() throws Exception {mvc.perform(get("/api/sistema/monitoreo").with(user("vendedor").roles("VENDEDOR"))).andExpect(status().isForbidden());}
 @Test void vendedorNoGeneraBackup() throws Exception {mvc.perform(post("/api/sistema/backup").with(user("vendedor").roles("VENDEDOR")).with(csrf())).andExpect(status().isForbidden());}
 @Test void adminSinCsrfNoGeneraBackup() throws Exception {mvc.perform(post("/api/sistema/backup").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());}
 @Test void adminPuedeVerSalud() throws Exception {mvc.perform(get("/actuator/health").with(user("admin").roles("ADMIN"))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));}
 @Test void adminPuedeVerMonitoreo() throws Exception {mvc.perform(get("/api/sistema/monitoreo").with(user("admin").roles("ADMIN"))).andExpect(status().isOk()).andExpect(jsonPath("$.salud").value("UP"));}
 @Test void vendedorNoCreaProductos() throws Exception {mvc.perform(post("/api/productos").with(user("vendedor").roles("VENDEDOR")).with(csrf()).contentType("application/json").content("{\"codigo\":\"T1\",\"nombre\":\"Prueba\",\"categoria\":\"Pruebas\",\"precioCompra\":1,\"precioVenta\":2,\"stockActual\":1,\"stockMinimo\":0}")).andExpect(status().isForbidden());}
 @Test void documentoInvalidoSeRechaza() throws Exception {mvc.perform(post("/api/clientes").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"dni\":\"abc\",\"nombres\":\"Prueba\",\"limiteCredito\":10}")).andExpect(status().isBadRequest());}
 @Test void dniSinAutorizacionSeRechaza() throws Exception {mvc.perform(post("/api/clientes/consulta-dni").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"dni\":\"12345678\",\"autorizado\":false}")).andExpect(status().isBadRequest());}
 @Test void bcryptNoAlmacenaTextoPlano(){String clave="Solo-Prueba-123!";String hash=encoder.encode(clave);assertNotEquals(clave,hash);assertTrue(encoder.matches(clave,hash));assertFalse(encoder.matches("otra",hash));}
}
