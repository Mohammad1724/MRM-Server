package com.mrm.server
import com.mrm.server.model.*
import org.junit.Assert.assertTrue
import org.junit.Test
class ServerValidationTest {
 @Test fun validDirectServer() {
  assertTrue(ServerValidation.validate("فرانکفورت","203.0.113.10","22","root",ProxyConfig()).isEmpty())
 }
 @Test fun invalidPortRejected() {
  assertTrue(ServerValidation.validate("x","host","70000","root",ProxyConfig()).isNotEmpty())
 }
 @Test fun proxyRequiresHost() {
  assertTrue(ServerValidation.validate("x","host","22","root",ProxyConfig(ProxyType.SOCKS5,"",1080)).isNotEmpty())
 }
 @Test fun validProxy() {
  assertTrue(ServerValidation.validate("x","host","22","root",ProxyConfig(ProxyType.HTTP,"127.0.0.1",8080)).isEmpty())
 }
 @Test fun fieldErrorsAreSpecific() {
  val errors = ServerValidation.validateFields("", "https://host/path", "", "", "", ProxyConfig())
  assertTrue(errors.keys.containsAll(listOf("name", "host", "port", "username", "password")))
 }
 @Test fun proxyFieldErrorsAreSpecific() {
  val errors = ServerValidation.validateFields(
   "x", "host", "22", "root", "secret",
   ProxyConfig(ProxyType.SOCKS5, "", 0, username = "proxy-user"),
   proxyPortText = ""
  )
  assertTrue(errors.keys.containsAll(listOf("proxyHost", "proxyPort", "proxyPassword")))
 }
 @Test fun validFieldsPass() {
  assertTrue(
   ServerValidation.validateFields(
    "فرانکفورت", "server.example.com", "22", "root", "secret",
    ProxyConfig(ProxyType.SOCKS5, "127.0.0.1", 1080)
   ).isEmpty()
  )
 }
}
