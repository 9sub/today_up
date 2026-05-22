package org.example.todayup.global.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class SwaggerUiRedirectController {

    @RequestMapping("/swagger-ui/index.html/{path}")
    public String redirectSwaggerUiAssets(@PathVariable String path) {
        return "redirect:/swagger-ui/" + path;
    }
}
