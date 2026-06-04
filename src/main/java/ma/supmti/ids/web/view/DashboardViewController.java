package ma.supmti.ids.web.view;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Serves the Thymeleaf dashboard shell; data is loaded client-side via REST + STOMP. */
@Controller
public class DashboardViewController {

    @GetMapping("/")
    public String dashboard() {
        return "dashboard";
    }
}
