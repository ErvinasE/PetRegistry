package com.example.petregistry.android.net;

import com.example.petregistry.android.model.Dto;

import java.util.List;
import java.util.Map;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.QueryMap;

/**
 * Every REST endpoint the app uses, as a Java interface.
 * <p>
 * Retrofit reads the annotations (@GET, @POST, @Path, @Body ...) and makes the real class at run time,
 * so there is no HTTP code to write by hand. It is like a typed API client in TypeScript, or an interface
 * in Go whose methods send HTTP requests. The paths are the same as in docs/README.md (endpoint table).
 * A method does not send anything by itself: it returns a Call, and Backend.call(...) sends it.
 */
public interface ApiService {

    // ---- public ----
    @GET("api/health")
    Call<Map<String, Object>> health();

    @POST("api/auth/login")
    Call<Dto.LoginResponse> login(@Body Dto.LoginRequest body);

    @POST("api/auth/register")
    Call<Dto.OwnerResponse> register(@Body Dto.OwnerRequest body);

    // ---- profile ----
    @GET("api/auth/me")
    Call<Dto.UserResponse> me();

    @PUT("api/owners/{id}")
    Call<Dto.OwnerResponse> updateOwner(@Path("id") int id, @Body Dto.OwnerRequest body);

    @PUT("api/caretakers/{id}")
    Call<Dto.Caretaker> updateCaretaker(@Path("id") int id, @Body Dto.CaretakerRequest body);

    // ---- pets ----
    @GET("api/pets")
    Call<List<Dto.Pet>> pets();

    @POST("api/pets")
    Call<Dto.Pet> createPet(@Body Dto.PetRequest body);

    @GET("api/pets/{id}")
    Call<Dto.Pet> pet(@Path("id") int id);

    @PUT("api/pets/{id}")
    Call<Dto.Pet> updatePet(@Path("id") int id, @Body Dto.PetRequest body);

    @DELETE("api/pets/{id}")
    Call<Void> deletePet(@Path("id") int id);

    // ---- services, caretakers, companies ----
    /** The filters are a map (type, city, minPrice, sort, lat, lng ...): only the keys that are set are sent. */
    @GET("api/services")
    Call<List<Dto.CareService>> services(@QueryMap Map<String, String> filters);

    @GET("api/services/{id}")
    Call<Dto.CareService> service(@Path("id") int id);

    @GET("api/services/{id}/caretakers")
    Call<List<Dto.Caretaker>> serviceCaretakers(@Path("id") int id);

    @GET("api/services/{id}/availability")
    Call<List<Dto.FreeSlot>> availability(@Path("id") int id, @Query("date") String date,
                                          @Query("caretakerId") Integer caretakerId);

    @GET("api/caretakers/{id}")
    Call<Dto.Caretaker> caretaker(@Path("id") int id);

    @GET("api/companies/{id}")
    Call<Dto.Company> company(@Path("id") int id);

    // ---- reservations ----
    @GET("api/reservations")
    Call<List<Dto.Reservation>> reservations(@QueryMap Map<String, String> filters);

    @GET("api/reservations/{id}")
    Call<Dto.Reservation> reservation(@Path("id") int id);

    @POST("api/reservations")
    Call<Dto.Reservation> book(@Body Dto.ReservationRequest body);

    @PUT("api/reservations/{id}")
    Call<Dto.Reservation> updateReservation(@Path("id") int id, @Body Dto.ReservationRequest body);

    @PATCH("api/reservations/{id}/status")
    Call<Dto.Reservation> changeStatus(@Path("id") int id, @Query("to") Dto.ReservationStatus to);

    // ---- reviews ----
    @GET("api/reservations/{id}/reviews")
    Call<List<Dto.Review>> reservationReviews(@Path("id") int id);

    @GET("api/reservations/{id}/review-targets")
    Call<List<Dto.ReviewTarget>> reviewTargets(@Path("id") int id);

    @POST("api/reservations/{id}/reviews")
    Call<Dto.Review> writeReview(@Path("id") int id, @Body Dto.ReviewRequest body);

    @GET("api/reviews")
    Call<List<Dto.Review>> reviews(@Query("targetUserId") Integer targetUserId,
                                   @Query("targetCompanyId") Integer targetCompanyId);

    @PUT("api/reviews/{id}")
    Call<Dto.Review> updateReview(@Path("id") int id, @Body Dto.ReviewRequest body);

    @DELETE("api/reviews/{id}")
    Call<Void> deleteReview(@Path("id") int id);

    // ---- calendar (caretaker) ----
    @GET("api/caretakers/{id}/calendar")
    Call<Dto.Calendar> calendar(@Path("id") int id);

    @GET("api/caretakers/{id}/calendar/day")
    Call<Dto.Day> calendarDay(@Path("id") int id, @Query("date") String date);

    @PUT("api/caretakers/{id}/work-hours")
    Call<Dto.Calendar> setWorkHours(@Path("id") int id, @Body Dto.WorkHoursRequest body);

    @PUT("api/caretakers/{id}/breaks")
    Call<Dto.Calendar> setBreaks(@Path("id") int id, @Body Dto.BreaksRequest body);

    @PATCH("api/caretakers/{id}/capacity")
    Call<Dto.Calendar> setCapacity(@Path("id") int id, @Query("value") int value);

    @POST("api/caretakers/{id}/time-off")
    Call<Dto.TimeOff> addTimeOff(@Path("id") int id, @Body Dto.TimeOffRequest body);

    @DELETE("api/time-off/{id}")
    Call<Void> deleteTimeOff(@Path("id") int id);

    // ---- messages ----
    @GET("api/reservations/{id}/messages")
    Call<List<Dto.Message>> messages(@Path("id") int id);

    @GET("api/reservations/{id}/participants")
    Call<List<Dto.Participant>> participants(@Path("id") int id);

    @POST("api/reservations/{id}/messages")
    Call<Dto.Message> sendMessage(@Path("id") int id, @Body Dto.MessageRequest body);

    @PATCH("api/reservations/{id}/messages/read")
    Call<Map<String, Integer>> markRead(@Path("id") int id);

    @GET("api/messages/unread")
    Call<Dto.UnreadSummary> unread();

    @PUT("api/messages/{id}")
    Call<Dto.Message> editMessage(@Path("id") int id, @Body Dto.EditBodyRequest body);

    @DELETE("api/messages/{id}")
    Call<Void> deleteMessage(@Path("id") int id);

    // ---- doing the service ----
    @GET("api/reservations/{id}/report")
    Call<Dto.Report> report(@Path("id") int id);

    @PUT("api/reservations/{id}/report")
    Call<Dto.Report> saveReport(@Path("id") int id, @Body Dto.ReportRequest body);

    /** The picture goes as multipart/form-data in a part named "file" (JPEG or PNG, at most 5 MB). */
    @Multipart
    @POST("api/reservations/{id}/photos")
    Call<Dto.Photo> uploadPhoto(@Path("id") int id, @Part MultipartBody.Part file);

    @DELETE("api/photos/{id}")
    Call<Void> deletePhoto(@Path("id") int id);

    @POST("api/reservations/{id}/incidents")
    Call<Dto.Incident> addIncident(@Path("id") int id, @Body Dto.IncidentRequest body);

    @DELETE("api/incidents/{id}")
    Call<Void> deleteIncident(@Path("id") int id);

    // ---- public comments on a provider profile ----
    @GET("api/caretakers/{id}/comments")
    Call<List<Dto.Comment>> caretakerComments(@Path("id") int id);

    @GET("api/companies/{id}/comments")
    Call<List<Dto.Comment>> companyComments(@Path("id") int id);

    @POST("api/caretakers/{id}/comments")
    Call<Dto.Comment> addCaretakerComment(@Path("id") int id, @Body Dto.CommentRequest body);

    @POST("api/companies/{id}/comments")
    Call<Dto.Comment> addCompanyComment(@Path("id") int id, @Body Dto.CommentRequest body);

    @PUT("api/comments/{id}")
    Call<Dto.Comment> editComment(@Path("id") int id, @Body Dto.EditBodyRequest body);
}
