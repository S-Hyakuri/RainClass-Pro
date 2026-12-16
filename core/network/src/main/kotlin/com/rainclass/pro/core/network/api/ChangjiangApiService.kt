package com.rainclass.pro.core.network.api

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Verified Changjiang Rain Classroom (`changjiang.yuketang.cn`) REST API contract.
 * Responses use [JsonElement] so [com.rainclass.pro.core.network.parser.ChangjiangResponseParser]
 * can tolerate subtle university/host schema variations without runtime crashes.
 */
interface ChangjiangApiService {

    @GET("api/v3/user/basic-info")
    suspend fun getUserBasicInfo(): Response<JsonElement>

    @GET("v2/api/web/userinfo")
    suspend fun getWebUserInfo(): Response<JsonElement>

    @GET("v2/api/web/courses/list")
    suspend fun getCourses(
        @Query("identity") identity: Int = 2,
    ): Response<JsonElement>

    @GET("v2/api/web/classrooms/{classroomId}")
    suspend fun getClassroomDetail(
        @Path("classroomId") classroomId: String,
        @Query("role") role: Int = 5,
    ): Response<JsonElement>

    @POST("api/v3/activities/received/")
    suspend fun getReceivedActivities(
        @Body body: JsonObject = JsonObject(emptyMap()),
    ): Response<JsonElement>

    @GET("api/v3/classroom/on-lesson")
    suspend fun getOnLessonClassrooms(): Response<JsonElement>

    @GET("api/v3/classroom/on-lesson-upcoming-exam")
    suspend fun getOnLessonUpcomingExam(): Response<JsonElement>

    @GET("mooc-api/v1/lms/user/user-courses/")
    suspend fun getMoocActiveCourses(
        @Query("status") status: Int = 1,
        @Query("page") page: Int = 1,
        @Query("no_page") noPage: Int = 1,
        @Query("term") term: String = "latest",
        @Query("uv_id") uvId: String? = null,
    ): Response<JsonElement>

    @GET("v2/api/web/logs/learn/{classroomId}")
    suspend fun getLearnLogs(
        @Path("classroomId") classroomId: String,
        @Query("actype") actype: Int = -1,
        @Query("page") page: Int = 0,
        @Query("offset") offset: Int = 50,
        @Query("sort") sort: Int = -1,
    ): Response<JsonElement>

    @GET("v2/api/web/cards/detlist/{cardsId}")
    suspend fun getCardDetList(
        @Path("cardsId") cardsId: String,
        @Query("classroom_id") classroomId: String,
    ): Response<JsonElement>

    // --- 0.3.0 Live Lesson Endpoints ---

    @POST("api/v3/lesson/checkin")
    suspend fun checkinLesson(
        @Body body: JsonObject,
    ): Response<JsonElement>

    @GET("api/v3/lesson/presentation/fetch")
    suspend fun fetchLessonPresentation(
        @Query("presentation_id") presentationId: String,
        @Header("Authorization") authorization: String? = null,
    ): Response<JsonElement>

    @POST("api/v3/lesson/problem/answer")
    suspend fun submitProblemAnswer(
        @Body body: JsonObject,
        @Header("Authorization") authorization: String? = null,
    ): Response<JsonElement>

    @POST("api/v3/lesson/problem/retry")
    suspend fun retryProblemAnswer(
        @Body body: JsonObject,
        @Header("Authorization") authorization: String? = null,
    ): Response<JsonElement>

    // --- 0.5.0 Historical Lesson (`type=14`) Playback Endpoints ---

    @GET("api/v3/lesson-summary/student")
    suspend fun getLessonSummaryStudent(
        @Query("lesson_id") lessonId: String,
    ): Response<JsonElement>

    @GET("api/v3/lesson-summary/student/presentation")
    suspend fun getLessonSummaryPresentation(
        @Query("lesson_id") lessonId: String,
        @Query("presentation_id") presentationId: String,
    ): Response<JsonElement>

    @GET("v2/api/web/lessonafter/{lessonId}/presentation")
    suspend fun getLessonAfterPresentation(
        @Path("lessonId") lessonId: String,
        @Query("classroom_id") classroomId: String? = null,
    ): Response<JsonElement>
}
