package com.scriptedgenius.filemanager.core.shizuku

import android.os.Parcel
import android.os.Parcelable

data class PrivilegedFileItem(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long
) : Parcelable {

    constructor(parcel: Parcel) : this(
        path = parcel.readString().orEmpty(),
        name = parcel.readString().orEmpty(),
        isDirectory = parcel.readByte() != 0.toByte(),
        sizeBytes = parcel.readLong(),
        lastModified = parcel.readLong()
    )

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(path)
        parcel.writeString(name)
        parcel.writeByte(if (isDirectory) 1 else 0)
        parcel.writeLong(sizeBytes)
        parcel.writeLong(lastModified)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<PrivilegedFileItem> {
        override fun createFromParcel(parcel: Parcel): PrivilegedFileItem = PrivilegedFileItem(parcel)
        override fun newArray(size: Int): Array<PrivilegedFileItem?> = arrayOfNulls(size)
    }
}
