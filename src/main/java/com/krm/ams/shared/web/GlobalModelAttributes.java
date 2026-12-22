package com.krm.ams.shared.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.krm.ams.identity.User;
import com.krm.ams.identity.UserNotFoundException;
import com.krm.ams.identity.UserService;

/**
 * Model attributes shared by all server-rendered (Thymeleaf) pages.
 */
@ControllerAdvice(annotations = Controller.class)
public class GlobalModelAttributes {

	private final FormatHelper formatHelper;
	private final UserService users;

	public GlobalModelAttributes(FormatHelper formatHelper, UserService users) {
		this.formatHelper = formatHelper;
		this.users = users;
	}

	@ModelAttribute("fmt")
	public FormatHelper formatHelper() {
		return formatHelper;
	}

	@ModelAttribute("currentUser")
	public User currentUser(@AuthenticationPrincipal UserDetails principal) {
		if (principal == null) {
			return null;
		}
		try {
			return users.getByEmail(principal.getUsername());
		}
		catch (UserNotFoundException ex) {
			return null;
		}
	}

}
