package io.github.anastaci1a.localica.ui.engine

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Rect
import io.github.anastaci1a.localica.ui.spec.*
import kotlin.math.*

@Immutable data class EdgeRanges(val left: Float,val top: Float,val right: Float,val bottom: Float) { init { require(listOf(left,top,right,bottom).all { it.isFinite() && it>0 }) }; internal fun values()=floatArrayOf(left,top,right,bottom) }
@Stable interface MotionRectView { val left: MotionValue; val top: MotionValue; val right: MotionValue; val bottom: MotionValue; fun value(): Rect; fun valueAt(stamp: FrameStamp): Rect }
internal data class EasedPlan(val stamp: FrameStamp,val core: UnitCurveSpec,val duration: Double,val sigma: Double,val tauIn: Double,val tauOut: Double=min(duration/8,sigma*.064)) { fun segment(x: Double,v: Double,q: Double,bounds: ClosedFloatingPointRange<Double>?=null)=Eased(x,v,q,core,duration,sigma,bounds,tauIn,this,tauOut).also { require(it.tauIn==tauIn && it.tauOut==tauOut) { "All bound channels must use the source plan" } } }
/** #854: one spring intent's shared finish frame and terminal bridge (U05 A2.2a), the analog of [EasedPlan]. */
internal class SpringPlan(val stamp: FrameStamp,val finish: Double,val tauOut: Double,val sigma: Double) {
    init { require(finish.isFinite() && finish>0 && tauOut.isFinite() && tauOut>0 && tauOut<=finish && sigma.isFinite() && sigma>0) }
    fun segment(x: Double,v: Double,q: Double,law: SpringLaw,range: Double,display: Double)=Damped(x,v,q,law.omega/sigma,law.zeta.toDouble(),range,display,finish,tauOut,this)
    companion object {
        /** finish = max(2 frames, every channel's settle envelope); tauOut = min(finish/8, .064 sigma, 1/slowest pole). Each state is x, v, q, omega_eff, zeta, range. */
        fun of(stamp: FrameStamp,sigma: Double,display: Double,states: List<DoubleArray>): SpringPlan {
            val finish=states.maxOf { settleEnvelope(it[0]-it[2],it[1],it[3],it[4],it[5]) }.coerceAtLeast(2*display)
            val slowest=states.minOf { val w=it[3]; val z=it[4]; if(z>1) w/(z+sqrt(z*z-1)) else z*w }
            return SpringPlan(stamp,finish,minOf(finish/8,.064*sigma,1/slowest),sigma)
        }
    }
}
private fun edges(rect: Rect)=floatArrayOf(rect.left,rect.top,rect.right,rect.bottom).also { require(it.all(Float::isFinite)) }
@Stable class MotionRect internal constructor(internal val clock: UiClock,initial: Rect,internal val ranges: EdgeRanges,key: Any=Any()): MotionRectView {
    private val initialEdges=edges(initial); internal val channels=Array(4) { MotionFloat(clock,initialEdges[it],ranges.values()[it],key=key to "edge$it") }; private var binding: Any?=null; private var last: Any?=null
    override val left: MotionValue get()=channels[0]; override val top: MotionValue get()=channels[1]; override val right: MotionValue get()=channels[2]; override val bottom: MotionValue get()=channels[3]
    override fun value()=Rect(left.value(),top.value(),right.value(),bottom.value())
    override fun valueAt(stamp: FrameStamp)=Rect(left.valueAt(stamp),top.valueAt(stamp),right.valueAt(stamp),bottom.valueAt(stamp))
    internal fun claim(owner: Any) { clock.checkMutation(); require(binding==null || binding===owner) { "Rectangle already has an expansion owner" }; binding=owner }
    internal fun prepare(target: Rect,plan: EasedPlan,owner: Any,velocity: DoubleArray?=null): List<MotionIntent> { clock.checkMutation(); require(binding==null || binding===owner); val values=edges(target); require(velocity==null || velocity.size==4 && velocity.all(Double::isFinite)); return channels.mapIndexed { i,m -> val x=m.rawValue(plan.stamp); val v=velocity?.get(i)?:m.rawVelocity(plan.stamp); val next=if(clock.context!!.access==MotionAccess.Reduced) Rest(values[i].toDouble()) else plan.segment(x,v,values[i].toDouble()); m.prepareSegment(next,values[i],plan.stamp,plan,if(clock.context!!.access==MotionAccess.Reduced) "Reduced" else "Continuous",velocity?.get(i)?.toFloat()) } }
    /** One analytic phase plus C1 edge residuals; the physical channels remain the expansion's bound rectangle. */
    /** #854: each edge maps its own axis phase (the main or the cross-axis snap phase) through [curve]; its rebase residual is a spring on that axis law. */
    internal fun prepareMapped(basis: ExpansionBasis,curve: Curve,phases: List<Trajectory>,target: DoubleArray,residuals: List<Trajectory>,plan: SpringPlan,owner: Any): List<MotionIntent> {
        clock.checkMutation(); require(binding==null || binding===owner)
        return channels.mapIndexed { i,m -> val start=basis.at(0.0)[i]; val delta=basis.delta(i)
            m.prepareSegment(MappedEdge(phases[i],curve,start,delta,residuals[i]),(start+delta*curve.at(target[i].toFloat())).toFloat(),plan.stamp,plan) }
    }
    internal fun prepareMapped(basis: ExpansionBasis,curve: Curve,phase: Trajectory,target: Double,plan: EasedPlan,owner: Any): List<MotionIntent> {
        clock.checkMutation(); require(binding==null || binding===owner)
        return channels.mapIndexed { i,m ->
            val start=basis.at(0.0)[i]; val delta=basis.delta(i); val p=phase.value(0.0); val v=phase.velocity(0.0)
            val residual=plan.segment(m.rawValue(plan.stamp)-start-delta*curve.at(p.toFloat()),m.rawVelocity(plan.stamp)-delta*curve.slope(p.toFloat())*v,0.0)
            m.prepareSegment(MappedEdge(phase,curve,start,delta,residual), (start+delta*curve.at(target.toFloat())).toFloat(),plan.stamp,plan)
        }
    }
    internal fun prepareDrive(target: Rect,stamp: FrameStamp,owner: Any?=null,velocity: DoubleArray?=null): List<MotionIntent> { clock.checkMutation(); require(binding==null && owner==null || binding===owner); val values=edges(target); require(velocity==null || velocity.size==4 && velocity.all(Double::isFinite)); return channels.mapIndexed { i,m -> m.prepareDrive(values[i],stamp,velocity?.get(i)) } }
    internal fun entries(intents: List<MotionIntent>)=channels.zip(intents)
    fun retarget(target: Rect,profile: MotionProfileId) { clock.checkMutation(); check(binding==null) { "Bound rectangle intents belong to ExpandCollapse" }; val values=edges(target); val identity=listOf(target,profile,clock.spec.motion[MotionProfile.valueOf(profile.name)],clock.context?.access); if(last==identity && channels.none { it.kind==3 }) return; val stamp=clock.stampNow; val intents=channels.mapIndexed { i,m -> m.prepare(values[i],profile,stamp,force=true)!! }; commitAtomic(entries(intents)); last=identity }
    fun drive(rect: Rect,stamp: FrameStamp) { clock.checkMutation(); check(binding==null) { "Bound rectangle intents belong to ExpandCollapse" }; commitAtomic(entries(prepareDrive(rect,stamp)),true); last=null }
    internal fun dispose() { channels.forEach { it.dispose() } }
}
@Composable fun rememberMotionRect(key: Any,initial: Rect,ranges: EdgeRanges): MotionRect { val clock=ownerClock(); val value=remember(clock,key) { MotionRect(clock,initial,ranges,key) }; require(value.ranges==ranges) { "Owner ranges are immutable" }; DisposableEffect(value) { onDispose { value.dispose() } }; return value }
