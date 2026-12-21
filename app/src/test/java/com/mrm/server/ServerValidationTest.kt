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
}
