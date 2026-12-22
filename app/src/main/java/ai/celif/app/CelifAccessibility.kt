package ai.celif.app
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Bundle
class CelifAccessibility : AccessibilityService() {
 companion object { var instance: CelifAccessibility? = null }
 override fun onServiceConnected() { instance = this }
 override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
 override fun onInterrupt() {}
 override fun onDestroy() { if (instance === this) instance = null; super.onDestroy() }
 fun tap(x: Float, y: Float): Boolean { val p=Path().apply { moveTo(x,y) }; return dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p,0,100)).build(),null,null) }
 fun swipe(x1: Float,y1: Float,x2: Float,y2: Float): Boolean { val p=Path().apply { moveTo(x1,y1); lineTo(x2,y2) }; return dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p,0,400)).build(),null,null) }
 fun type(text: String): Boolean { val root=rootInActiveWindow ?: return false; val target=findEditable(root) ?: return false; return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text) }) }
 private fun findEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? { if(node.isEditable) return node; for(i in 0 until node.childCount){ val c=node.getChild(i) ?: continue; val result=findEditable(c); if(result!=null) return result }; return null }
}