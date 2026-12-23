package com.ecochallenge.controller;
import com.ecochallenge.dto.request.CategoryRequest;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.model.Category;
import com.ecochallenge.repository.CategoryRepository;
import com.ecochallenge.exception.*;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class CategoryController {
    private final CategoryRepository repo;
    private final com.ecochallenge.service.AuditService audit;
    public CategoryController(CategoryRepository repo, com.ecochallenge.service.AuditService audit){ this.repo=repo; this.audit=audit; }

    @GetMapping({"/api/categories", "/api/v1/categories"})
    public List<Category> list(){ return repo.findAll(); }

    @PostMapping({"/api/admin/categories", "/api/v1/admin/categories"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Category> create(@Valid @RequestBody CategoryRequest req){
        Category c = new Category(); c.setName(req.getName().trim()); c.setDescription(req.getDescription()); c.setIcon(req.getIcon());
        c.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        Long id = repo.create(c); audit.record("CREATE_CATEGORY", "CATEGORY", id, c.getName()); return ResponseEntity.ok(repo.findById(id).orElseThrow());
    }

    @PutMapping({"/api/admin/categories/{id}", "/api/v1/admin/categories/{id}"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Category> update(@PathVariable Long id, @Valid @RequestBody CategoryRequest req){
        Category current = repo.findById(id).orElseThrow(() -> new NotFoundException("Category not found"));
        Category c = new Category(); c.setName(req.getName().trim()); c.setDescription(req.getDescription()); c.setIcon(req.getIcon());
        c.setSortOrder(req.getSortOrder() == null ? current.getSortOrder() : req.getSortOrder());
        repo.update(id, c); audit.record("UPDATE_CATEGORY", "CATEGORY", id, c.getName()); return ResponseEntity.ok(repo.findById(id).orElseThrow());
    }

    @DeleteMapping({"/api/admin/categories/{id}", "/api/v1/admin/categories/{id}"})
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiMessage> delete(@PathVariable Long id){
        Category current = repo.findById(id).orElseThrow(() -> new NotFoundException("Category not found"));
        try { repo.delete(id); } catch (Exception e) { throw new BadRequestException("Category is in use and cannot be deleted"); }
        audit.record("DELETE_CATEGORY", "CATEGORY", id, current.getName());
        return ResponseEntity.ok(new ApiMessage("Deleted"));
    }
}
