package com.ledger.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

@Configuration
@EnableWs
public class WebServiceConfig {

    @Bean
    public XsdSchema usersSchema() {
        return new SimpleXsdSchema(new ClassPathResource("xsd/users.xsd"));
    }

    // Bean name "users" -> WSDL served at /ws/users.wsdl
    @Bean(name = "users")
    public DefaultWsdl11Definition usersWsdl(XsdSchema usersSchema) {
        DefaultWsdl11Definition def = new DefaultWsdl11Definition();
        def.setPortTypeName("UsersPort");
        def.setLocationUri("/ws");
        def.setTargetNamespace("http://ledger.com/ws/users");
        def.setSchema(usersSchema);
        return def;
    }
}