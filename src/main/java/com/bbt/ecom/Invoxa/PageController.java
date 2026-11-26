package com.bbt.ecom.Invoxa;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class PageController {
	@GetMapping("/verify-email")
	String verifyEmailPage() {
		return "forward:/index.html";
	}
}
