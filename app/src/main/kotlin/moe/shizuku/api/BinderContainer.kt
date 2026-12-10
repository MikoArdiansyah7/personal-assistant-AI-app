package moe.shizuku.api

import android.os.IBinder
import android.os.Parcel
import android.os.Parcelable

class BinderContainer : Parcelable {
    @JvmField
    var binder: IBinder?

    constructor(binder: IBinder?) {
        this.binder = binder
    }

    protected constructor(`in`: Parcel) {
        this.binder = `in`.readStrongBinder()
    }

    override fun describeContents(): Int = 0

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeStrongBinder(binder)
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<BinderContainer> = object : Parcelable.Creator<BinderContainer> {
            override fun createFromParcel(source: Parcel): BinderContainer = BinderContainer(source)
            override fun newArray(size: Int): Array<BinderContainer?> = arrayOfNulls(size)
        }
    }
}
