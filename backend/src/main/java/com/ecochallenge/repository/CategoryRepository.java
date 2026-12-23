package com.ecochallenge.repository;
import com.ecochallenge.model.Category;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.support.*;
import org.springframework.stereotype.Repository;
import java.sql.*; import java.util.*;

@Repository
public class CategoryRepository {
    private final JdbcTemplate jdbc;
    public CategoryRepository(JdbcTemplate jdbc){ this.jdbc=jdbc; }
    private final RowMapper<Category> mapper = (rs,rn) -> {
        Category c=new Category(); c.setId(rs.getLong("id")); c.setName(rs.getString("name"));
        c.setDescription(rs.getString("description")); c.setIcon(rs.getString("icon")); c.setSortOrder(rs.getInt("sort_order")); return c; };
    public List<Category> findAll(){ return jdbc.query("SELECT * FROM categories ORDER BY sort_order, name", mapper); }
    public Optional<Category> findById(Long id){ return jdbc.query("SELECT * FROM categories WHERE id=?", mapper, id).stream().findFirst(); }
    public Long create(Category c){
        KeyHolder kh=new GeneratedKeyHolder();
        jdbc.update(con->{ PreparedStatement ps=con.prepareStatement("INSERT INTO categories(name,description,icon,sort_order) VALUES(?,?,?,?)", Statement.RETURN_GENERATED_KEYS);
            ps.setString(1,c.getName()); ps.setString(2,c.getDescription()); ps.setString(3,c.getIcon()); ps.setInt(4,c.getSortOrder()); return ps; }, kh);
        return kh.getKey().longValue();
    }
    public void update(Long id, Category c){ jdbc.update("UPDATE categories SET name=?,description=?,icon=?,sort_order=? WHERE id=?", c.getName(), c.getDescription(), c.getIcon(), c.getSortOrder(), id); }
    public void delete(Long id){ jdbc.update("DELETE FROM categories WHERE id=?", id); }
}
