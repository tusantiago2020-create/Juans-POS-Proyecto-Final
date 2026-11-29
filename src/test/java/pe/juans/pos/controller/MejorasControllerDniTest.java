package pe.juans.pos.controller;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class MejorasControllerDniTest {
 private final ObjectMapper json=new ObjectMapper();
 private final MejorasController controller=new MejorasController(null,null,json," ");
 @Test void exigeOchoDigitos(){assertThrows(IllegalArgumentException.class,()->controller.consultarDni(Map.of("dni","123","autorizado",true)));}
 @Test void exigeAutorizacion(){assertThrows(IllegalArgumentException.class,()->controller.consultarDni(Map.of("dni","00000000")));}
 @Test void tokenVacio(){assertThrows(IllegalStateException.class,()->controller.consultarDni(Map.of("dni","00000000","autorizado",true)));}
 @Test void leeNombreCompleto() throws Exception {
  var n=json.readTree("{\"document_number\":\"00000000\",\"full_name\":\"CLIENTE FICTICIO\"}");
  assertEquals("CLIENTE FICTICIO",MejorasController.datosDni("00000000",n).get("nombres"));
 }
 @Test void combinaCampos() throws Exception {
  var n=json.readTree("{\"document_number\":\"00000000\",\"first_name\":\"NOMBRE\",\"first_last_name\":\"APELLIDO\",\"second_last_name\":\"PRUEBA\"}");
  assertEquals("NOMBRE APELLIDO PRUEBA",MejorasController.datosDni("00000000",n).get("nombres"));
 }
 @Test void rechazaDocumentoDistinto() throws Exception {
  var n=json.readTree("{\"document_number\":\"00000001\",\"full_name\":\"CLIENTE FICTICIO\"}");
  assertThrows(IllegalStateException.class,()->MejorasController.datosDni("00000000",n));
 }
}
