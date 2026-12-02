package com.mywallet.modules.categories;

import com.mywallet.common.ApiResponse;
import com.mywallet.modules.users.UserEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CategoryRepository categoryRepository;

    public CategoryController(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> listCategories(@AuthenticationPrincipal UserEntity user) {
        Long uid = user != null ? user.getId() : -1L;
        List<Map<String, Object>> items = categoryRepository.findByIsSystemTrueOrUserIdOrderByIdAsc(uid)
                .stream()
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("name", c.getName());
                    m.put("type", c.getType());
                    m.put("iconKey", c.getIconKey());
                    m.put("colorHex", c.getColorHex());
                    return m;
                }).toList();
        return ResponseEntity.ok(ApiResponse.ok("Danh sách danh mục", items));
    }
}
