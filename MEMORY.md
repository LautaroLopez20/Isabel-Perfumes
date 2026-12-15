Isabel Perfumes - CQRS Public Query Service Refactoring
========================================================

Date: 2026-12-14
Purpose: Eliminate in-memory pagination/sorting from public API; move to SQL-level ORDER BY with Pageable

KEY CHANGES:
1. PerfumeRepository: Add `findPublicWithOrder(... Pageable)` with JPQL ORDER BY
2. New PublicPerfumeQueryService: uses Pageable, projects to DTO, batch loads families/images
3. PublicPerfumeController: switches to PublicPerfumeQueryService for list/destacados
4. PublicPerfumeService: remove PUBLIC_ORDER comparator and in-memory slice/sort
5. Tests: create PublicPerfumeQueryServiceTest, adapt existing tests

ORDER RULE (JPQL): case when p.stock > 0 then 0 else 1 end,
  p.destacado desc, p.nuevo desc, p.createdAt desc, p.id desc

DTO: PublicPerfumeResponse record (unchanged JSON contract)