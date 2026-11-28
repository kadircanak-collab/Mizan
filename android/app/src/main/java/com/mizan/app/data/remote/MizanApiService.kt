package com.mizan.app.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface MizanApiService {

    @GET("health")
    suspend fun getHealth(): HealthResponseDto

    // --- Profile & Metabolism ---
    @GET("api/v1/profile")
    suspend fun getProfile(): ProfileResponseDto

    @PUT("api/v1/profile")
    suspend fun updateProfile(@Body request: ProfileRequestDto): ProfileResponseDto

    @POST("api/v1/profile/preview")
    suspend fun previewProfile(@Body request: ProfileRequestDto): ProfilePreviewResponseDto

    // --- Food Catalog ---
    @GET("api/v1/foods")
    suspend fun searchFoods(
        @Query("q") query: String? = null,
        @Query("category") category: String? = null,
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0,
    ): FoodListResponseDto

    @GET("api/v1/foods/{food_id}")
    suspend fun getFood(@Path("food_id") foodId: Int): FoodItemDto

    @POST("api/v1/foods")
    suspend fun createFood(@Body request: CreateFoodRequestDto): FoodItemDto

    // --- Daily Summary & History ---
    @GET("api/v1/days/{log_date}")
    suspend fun getDailySummary(@Path("log_date") logDate: String): DailySummaryResponseDto

    @GET("api/v1/days/history")
    suspend fun getHistory(
        @Query("end_date") endDate: String? = null,
        @Query("days") days: Int = 7,
    ): HistorySummaryResponseDto

    // --- Meals & Hybrid NLP ---
    @POST("api/v1/meals")
    suspend fun createMeal(@Body request: CreateMealRequestDto): MealEntryDto

    @PUT("api/v1/meals/{meal_id}")
    suspend fun updateMeal(
        @Path("meal_id") mealId: Int,
        @Body request: UpdateMealRequestDto,
    ): MealEntryDto

    @DELETE("api/v1/meals/{meal_id}")
    suspend fun deleteMeal(@Path("meal_id") mealId: Int): DeleteResponseDto

    @POST("api/v1/meals/parse")
    suspend fun parseMeal(@Body request: ParseMealRequestDto): ParseMealResponseDto

    // --- Saved Meal Templates ---
    @GET("api/v1/templates")
    suspend fun getTemplates(): List<SavedMealTemplateDto>

    @POST("api/v1/templates")
    suspend fun createTemplate(@Body request: CreateTemplateRequestDto): SavedMealTemplateDto

    @POST("api/v1/templates/{template_id}/apply")
    suspend fun applyTemplate(
        @Path("template_id") templateId: Int,
        @Body request: ApplyTemplateRequestDto,
    ): MealEntryDto

    @DELETE("api/v1/templates/{template_id}")
    suspend fun deleteTemplate(@Path("template_id") templateId: Int): DeleteResponseDto

    // --- AI Settings (Gemini API) ---
    @GET("api/v1/settings/ai")
    suspend fun getAiSettings(): AiSettingsResponseDto

    @PUT("api/v1/settings/ai")
    suspend fun updateAiSettings(@Body request: AiSettingsUpdateRequestDto): AiSettingsResponseDto

    @POST("api/v1/settings/ai/test")
    suspend fun testAiSettings(): AiTestResponseDto
}
