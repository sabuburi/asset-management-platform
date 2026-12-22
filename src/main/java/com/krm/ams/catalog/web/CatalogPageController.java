package com.krm.ams.catalog.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.krm.ams.catalog.CatalogService;

@Controller
public class CatalogPageController {

	private final CatalogService catalog;

	public CatalogPageController(CatalogService catalog) {
		this.catalog = catalog;
	}

	@GetMapping("/staff/catalog")
	@PreAuthorize("hasRole('STAFF')")
	public String catalogPage(Model model) {
		model.addAttribute("categories", catalog.listCategories());
		model.addAttribute("locations", catalog.listLocations());
		model.addAttribute("items", catalog.listItems(true));
		return "staff/catalog";
	}

	@PostMapping("/staff/catalog/categories")
	@PreAuthorize("hasRole('STAFF')")
	public String createCategory(@RequestParam String name, RedirectAttributes redirect) {
		try {
			catalog.createCategory(name);
			redirect.addFlashAttribute("success", "Category created.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/catalog";
	}

	@PostMapping("/staff/catalog/locations")
	@PreAuthorize("hasRole('STAFF')")
	public String createLocation(@RequestParam String code, @RequestParam(required = false) String description,
			RedirectAttributes redirect) {
		try {
			catalog.createLocation(code, description);
			redirect.addFlashAttribute("success", "Location created.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/catalog";
	}

	@PostMapping("/staff/catalog/items")
	@PreAuthorize("hasRole('STAFF')")
	public String createItem(@RequestParam String name, @RequestParam(required = false) String description,
			@RequestParam(required = false) Long categoryId, @RequestParam(required = false) String unit,
			RedirectAttributes redirect) {
		try {
			catalog.createItem(name, description, categoryId, unit);
			redirect.addFlashAttribute("success", "Item created.");
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/catalog";
	}

	@GetMapping("/staff/catalog/items/{id}/edit")
	@PreAuthorize("hasRole('STAFF')")
	public String editItemPage(@PathVariable Long id, Model model, RedirectAttributes redirect) {
		try {
			model.addAttribute("item", catalog.getItem(id));
			model.addAttribute("categories", catalog.listCategories());
			return "staff/item-edit";
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
			return "redirect:/staff/catalog";
		}
	}

	@PostMapping("/staff/catalog/items/{id}")
	@PreAuthorize("hasRole('STAFF')")
	public String updateItem(@PathVariable Long id, @RequestParam String name,
			@RequestParam(required = false) String description,
			@RequestParam(required = false) Long categoryId, @RequestParam(required = false) String unit,
			RedirectAttributes redirect) {
		try {
			catalog.updateItemDetails(id, name, description, categoryId, unit);
			redirect.addFlashAttribute("success", "Item updated.");
			return "redirect:/staff/catalog";
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
			return "redirect:/staff/catalog/items/" + id + "/edit";
		}
	}

	@PostMapping("/staff/catalog/items/{id}/toggle")
	@PreAuthorize("hasRole('STAFF')")
	public String toggleItem(@PathVariable Long id, RedirectAttributes redirect) {
		try {
			var item = catalog.getItem(id);
			catalog.setItemActive(id, !item.isActive());
			redirect.addFlashAttribute("success", item.getName() + (item.isActive() ? " deactivated." : " activated."));
		}
		catch (RuntimeException ex) {
			redirect.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/staff/catalog";
	}

}
