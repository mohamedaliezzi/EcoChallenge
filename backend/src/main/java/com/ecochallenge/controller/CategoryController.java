package com.ecochallenge.controller;
import com.ecochallenge.dto.request.CategoryRequest;
import com.ecochallenge.dto.response.ApiMessage;
import com.ecochallenge.model.Category;
import com.ecochallenge.repository.CategoryRepository;
import com.ecochallenge.exception.*;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class CategoryController {
    private final CategoryRepository repo;
    public CategoryController(CategoryRepository repo){ this.repo=repo; }

    @GetMapping("/api/categories")
    public List<Category> list(){ return repo.findAll(); }

    @PostMapping("/api/admin/categories")
    public ResponseEntity<Category> create(@Valid @RequestBody CategoryRequest req){
        Category c = new Category(); c.setName(req.getName().trim()); c.setDescription(req.getDescription()); c.setIcon(req.getIcon());
        Long id = repo.create(c); return ResponseEntity.ok(repo.findById(id).orElseThrow());
    }

    @PutMapping("/api/admin/categories/{id}")
    public ResponseEntity<Category> update(@PathVariable Long id, @Valid @RequestBody CategoryRequest req){
        repo.findById(id).orElseThrow(() -> new NotFoundException("Category not found"));
        Category c = new Category(); c.setName(req.getName().trim()); c.setDescription(req.getDescription()); c.setIcon(req.getIcon());
        repo.update(id, c); return ResponseEntity.ok(repo.findById(id).orElseThrow());
    }

    @DeleteMapping("/api/admin/categories/{id}")
    public ResponseEntity<ApiMessage> delete(@PathVariable Long id){
        repo.findById(id).orElseThrow(() -> new NotFoundException("Category not found"));
        try { repo.delete(id); } catch (Exception e) { throw new BadRequestException("Category is in use and cannot be deleted"); }
        return ResponseEntity.ok(new ApiMessage("Deleted"));
    }
}
