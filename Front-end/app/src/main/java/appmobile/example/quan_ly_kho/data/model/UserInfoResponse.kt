package appmobile.example.quan_ly_kho.data.model
import com.google.gson.annotations.SerializedName
data class UserInfoResponse(
    @SerializedName(value = "userId", alternate = ["userID"])
    val userID: Int,
    @SerializedName("fullName")
    val fullName: String,
    @SerializedName("role")
    val role: String,
    @SerializedName("phone_Email")
    val phone_Email: String? = null,
    @SerializedName("status")
    val status: Boolean = true
)
