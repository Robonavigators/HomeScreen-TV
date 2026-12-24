package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.*;

public class HomeAssistantApiTest {
    @Test public void acceptsHttpsAndExplicitPrivateHttp(){
        assertEquals("https://ha.example.org:8123",HomeAssistantApi.validateOrigin("https://ha.example.org:8123/",false));
        assertEquals("http://192.168.1.12:8123",HomeAssistantApi.validateOrigin("http://192.168.1.12:8123",true));
    }
    @Test public void rejectsUnsafeOrigins(){
        String[] invalid={"http://8.8.8.8:8123","http://homeassistant.local:8123","https://user:pass@ha.example","https://ha.example/api","https://ha.example/?token=secret","file:///tmp/file","http://192.168.01.1"};
        for(String url:invalid)try{HomeAssistantApi.validateOrigin(url,true);fail(url);}catch(IllegalArgumentException expected){}
        try{HomeAssistantApi.validateOrigin("http://192.168.1.12",false);fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void limitsActionsToIndividualLightsAndSwitches(){
        assertEquals("/api/services/light/turn_on",HomeAssistantApi.servicePath("light.desk",true));
        assertEquals("/api/services/switch/turn_off",HomeAssistantApi.servicePath("switch.lamp",false));
        for(String id:new String[]{"lock.front_door","switch.a/b","switch.all,light.desk","light.*","climate.room"}){
            try{HomeAssistantApi.servicePath(id,true);fail(id);}catch(IllegalArgumentException expected){}
        }
    }
}
