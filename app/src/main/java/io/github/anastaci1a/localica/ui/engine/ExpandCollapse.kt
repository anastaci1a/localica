package io.github.anastaci1a.localica.ui.engine

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Rect
import io.github.anastaci1a.localica.BuildConfig
import io.github.anastaci1a.localica.ui.spec.*
import kotlin.math.*
import kotlinx.coroutines.flow.first

private val IdentityCurve=Curve.linear(0f,1f)
/** #854 review S2: release builds record an unproven spring extremum here instead of throwing (U05 "validate, never clamp"). */
internal object SpringBandTelemetry { @Volatile var violations=0L; @Volatile var last: String?=null; @Volatile var strict: Boolean=BuildConfig.DEBUG }
/** #854: a covered owner's spring model, its surface kind and the variant that kind selects. */
internal data class ResolvedPopupLaw(val model: PopupMotionModel,val kind: PopupKind,val variant: PopupMotionVariant)
private fun coordinates(r: Rect)=doubleArrayOf(r.left.toDouble(),r.top.toDouble(),r.right.toDouble(),r.bottom.toDouble())
@Immutable data class ExpansionBasis(val startBounds: Rect,val endBounds: Rect,val density: Float,val durationTravelPx: Float?=null) {
    private val start=coordinates(startBounds); private val end=coordinates(endBounds); private val deltas=DoubleArray(4) { end[it]-start[it] }; val edgeIndex: Int; val edgeTravelPx: Float
    init { require(density.isFinite() && density>0 && (start+end).all(Double::isFinite) && startBounds.left<=startBounds.right && startBounds.top<=startBounds.bottom && endBounds.left<=endBounds.right && endBounds.top<=endBounds.bottom); edgeIndex=(0..3).maxBy { abs(deltas[it]) }; edgeTravelPx=abs(deltas[edgeIndex]).toFloat(); require(edgeTravelPx.isFinite() && (durationTravelPx==null || durationTravelPx.isFinite() && durationTravelPx>=0f)) }
    internal fun delta(i: Int)=deltas[i]
    internal fun at(p: Double)=DoubleArray(4) { (1-p)*start[it]+p*end[it] }
    internal fun rect(p: Double)=at(p).let { Rect(it[0].toFloat(),it[1].toFloat(),it[2].toFloat(),it[3].toFloat()) }
}
sealed interface BasisChange { data object Rescale: BasisChange; data object Rebase: BasisChange }
enum class ExpansionReason { User,Programmatic,Restore,Cancel }
@Immutable data class ReleaseDecision(val expanded: Boolean,val durationSeconds: Float,val handOffVelocity: Float)
/** Bound an existing sample without reading or owning motion state. */
fun boundedProgress(sample: Float, curve: Curve? = null): Float =
    (curve?.at(sample) ?: sample).coerceIn(0f, 1f)

@Stable interface ExpansionView {
    val phase: MotionValue
    val expanded: Boolean
    val inContact: Boolean
    val canContact: Boolean
    /** Bounded presentation values share the owner; geometry continues to read the raw phase. */
    fun boundedProgress(curve: Curve? = null): Float = boundedProgress(phase.value(), curve)
}
/** Whether a sampled expansion [phase] is the collapsed rest: exactly 0, with no tolerance. */
internal fun collapsedPhase(phase: Float): Boolean = phase == 0f
internal fun expansionDuration(spec: ExpansionSpec,travel: Double,reference: Double,p: Double,v: Double,q: Double,sigma: Double,display: Double): Double { val full=spec.referenceDurationMs/1000.0; val objectTime=max(spec.floorMs/1000.0,full*(travel/reference).pow(spec.sizeExponent.toDouble())); val raw=sigma*objectTime*(spec.positionFloor+(1.0-spec.positionFloor)*abs(q-p))/max(1.0,abs(v*sigma*objectTime/full)/spec.velocityKnee).pow(spec.velocityExponent.toDouble()); return max(raw,2*display).also { require(it.isFinite() && it.toFloat().isFinite()) } }
// Each state is x,v,q,lower,upper. Residuals are Double analysis, not additional motion owners.
internal fun boundedPlan(stamp: FrameStamp,core: UnitCurveSpec,T: Double,sigma: Double,states: List<DoubleArray>): EasedPlan {
    val curve=unitCurve(core); val extrema=curveExtrema(core); var tin=min(sigma/120,T/4); var tout=min(T/8,sigma*.064)
    for(s in states) { val d=s[2]-s[0]; val B=abs(d)/T*core.maxSlope; val a=s[0]+d*extrema.start; val b=s[0]+d*extrema.endInclusive; require(min(a,b)>=s[3] && max(a,b)<=s[4]) { "Core is infeasible for the incoming bounded state" }; if(s[1]!=0.0) { val room=if(s[1]>0) s[4]-s[0] else s[0]-s[3]; require(room>0) { "Unreachable outward boundary state ${s.toList()}" }; tin=min(tin,room/(.149*(abs(s[1])+B)+if(s[1]*d>0) B else 0.0)) } }
    fun limits(s: DoubleArray,tau: Double,terminal: Boolean): ClosedFloatingPointRange<Double> { val u=if(terminal) 1-tau/T else tau/T; val x=s[0]+(s[2]-s[0])*curve.at(u); val v=(s[2]-s[0])*curve.at(u,true)/T; return if(terminal) hermiteExtrema(x,v,s[2],0.0,tau) else hermiteExtrema(s[0],s[1],x,v,tau) }
    while(states.any { val r=limits(it,tout,true); r.start<it[3] || r.endInclusive>it[4] }) { tout/=2; require(tout>0) { "Unrepresentable terminal bridge" } }
    require(tin>0 && tin.isFinite()); states.forEach { val r=limits(it,tin,false); require(r.start>=it[3] && r.endInclusive<=it[4]) { "Startup bridge escaped its proven band" } }; return EasedPlan(stamp,core,T,sigma,tin,tout)
}
/** #1083: a Fluid channel's spring from (x, v) toward q in closed form. A queued action is a second spring that starts [due] seconds in from the first one's exact state,
 * so its time is data and needs no timer. Each spring rests once the finish rule holds for good; a [plain] channel (the melt) tests its distance alone. */
internal class FluidSpring(private val x: Double,private val v: Double,private val q: Double,spring: SpringLaw,sigma: Double,tolerance: Double,plain: Boolean=false,private val due: Double=Double.POSITIVE_INFINITY,end: Double=q,then: SpringLaw=spring,atLeast: Double=0.0): Trajectory {
    override val kind=2; private val kernel=SpringKernel(spring.omega/sigma,spring.zeta.toDouble())
    private val finish=run { val omega=spring.omega/sigma; val zeta=spring.zeta.toDouble(); fun speed(t: Double)=if(plain) 0.0 else kernel.response(x-q,v,t,true)
        var t=settleEnvelope(x-q,v,omega,zeta,tolerance*tolerance/(SettleThreshold+(if(plain) 0.0 else 2*zeta/omega)*SettleVelocityThreshold))
        for(step in doubleArrayOf(.016,.001,.0001)) while(t>=step && fluidFinished(q+kernel.response(x-q,v,t-step,false),speed(t-step),q,omega,zeta,tolerance)) t-=step; t }
    private val next: FluidSpring?=if(due.isInfinite()) null else FluidSpring(own(due,false),own(due,true),end,then,sigma,tolerance,plain)
    override val duration: Double=maxOf(atLeast,if(next==null) finish else due+next.duration)
    private fun own(t: Double,d: Boolean)=when { t<=0 -> if(d) v else x; t>=finish -> if(d) 0.0 else q; else -> kernel.response(x-q,v,t,d)+if(d) 0.0 else q }
    private fun sample(t: Double,d: Boolean): Double=if(next!=null && t>=due) next.sample(t-due,d) else own(t,d)
    override fun value(t: Double)=sample(t,false)
    override fun velocity(t: Double)=sample(t,true)
}
@Stable class ExpandCollapse internal constructor(private val clock: UiClock,private var spec: ExpansionSpec,initiallyExpanded: Boolean,private val key: Any=Any()): ExpansionView {
    private val motion=MotionFloat(clock,if(initiallyExpanded) 1f else 0f,1f,key=key to "phase"); override val phase: MotionValue get()=motion
    private var logical by mutableStateOf(initiallyExpanded); override val expanded get()=logical; private var touching by mutableStateOf(false); override val inContact get()=touching
    /** #854: the spring model this owner runs instead of [spec]; null keeps the Eased law. */
    internal var popupLaw: ResolvedPopupLaw?=null; private set
    /** #854 §1.6: the private cross-axis snap phase, committed atomically with [motion] and never published. */
    private var cross: MotionFloat?=null
    /** #854 §1.3: the time scale captured when a spring flight leaves rest; every later segment of that flight keeps it. */
    private var flightSigma=1.0
    /** #1083: a Fluid window's queued channels, committed atomically with [motion]: kick 0 and kick 1 (0 to 1), melt (dp), zoom (0 to 1) and the radius lane (menu widths). A retained face has none. */
    internal var companions: List<MotionFloat> = emptyList(); private set
    /** Which queue the companions ran last, the Open one or the Close one, and its time zero while no hold has dropped it. */
    private var opened=false; private var queuedAt: FrameStamp?=null
    /** The radius lane's open end: the menu corner in menu widths. */
    internal var cornerRatio=.5f
    internal fun usePopupLaw(model: PopupMotionModel,kind: PopupKind) {
        clock.checkMutation(); check(!disposed); val variant=model.variant(kind)
        popupLaw=if(variant==PopupMotionVariant.Legacy) null else ResolvedPopupLaw(model,kind,variant)
        if(cross==null && variant in setOf(PopupMotionVariant.CrossAxisSnap,PopupMotionVariant.Auto)) cross=MotionFloat(clock,motion.rawValue(clock.stampNow).toFloat(),1f,key=key to "cross").also { it.onRest={ notifyLifecycle() } }
    }
    private var held by mutableStateOf(false)
    private var basis by mutableStateOf<ExpansionBasis?>(null); override val canContact: Boolean get()=if(held || boundCurve!=null || popupLaw!=null) false else basis?.let { b -> clock.context?.let { ctx -> b.edgeTravelPx>=1f && finiteExpansionFinish(capturedSpec(),b.edgeTravelPx.toDouble()/ctx.fullPlayerReferenceTravelPx,ctx.displayIntervalSeconds.toDouble()) } }?:false; private var bound: MotionRect?=null; private var boundCurve: Curve?=null; private var nativeBoundary: Float?=null; private var nativeSide=false; private var pendingNative by mutableStateOf<Boolean?>(null); internal var nativeGeneration=0L; private set; internal var pendingBasis: ExpansionBasis?=null; private set; internal var pendingTarget: Boolean?=null; private set
    private data class Contact(val basis: ExpansionBasis,val reference: Double,val p: Double,val edges: DoubleArray?,val previousTarget: Boolean,val spec: ExpansionSpec)
    internal val lifecycle=linkedSetOf<(Boolean)->Unit>(); internal fun owns(rect: MotionRectView)=bound===rect
    internal val ownerClock get()=clock
    private val physicalRest: Boolean get() { motion.epoch.intValue; cross?.epoch?.intValue; companions.forEach { it.epoch.intValue }; bound?.channels?.forEach { it.epoch.intValue }; return motion.settled && cross?.settled!=false && companions.all { it.settled } && bound?.channels?.all { it.settled }!=false }
    internal val awaitingNativeGate get()=!held && pendingNative!=null && physicalRest
    internal val retirementReady get()=!held && pendingNative==null && physicalRest
    internal val nativeOpening get()=pendingNative
    internal fun nativeGateCurrent(generation: Long,opening: Boolean) =
        !disposed && generation==nativeGeneration && pendingNative==opening && awaitingNativeGate
    /** A receipt can arrive while its home owns presentation. Resume only the retained current gate. */
    internal suspend fun awaitNativeGate(generation: Long,opening: Boolean): Boolean {
        clock.checkMutation()
        snapshotFlow { disposed || generation!=nativeGeneration || pendingNative!=opening || awaitingNativeGate }.first { it }
        clock.checkMutation()
        return nativeGateCurrent(generation,opening)
    }
    /** Native readiness is an intent barrier, never an elapsed-frame cutoff. The #608 trajectory rests at the seam before admission. */
    internal fun nativeGate(at: Float) { clock.checkMutation(); require(at.isFinite() && at in 0f..1f); check(nativeBoundary==null && !motion.presented || nativeBoundary==at); nativeBoundary=at
        if(companions.isEmpty() && popupLaw?.variant==PopupMotionVariant.Fluid) companions=listOf("kick0","kick1","melt","zoom","radius").map { name -> MotionFloat(clock,if(name=="radius") .5f else 0f,1f,key=key to name).also { it.onRest={ notifyLifecycle() } } } }
    internal fun acknowledgeNativeGate(generation: Long): Boolean {
        clock.checkMutation(); if(disposed || generation!=nativeGeneration || !awaitingNativeGate) return false
        // A canceled, unadmitted opening returns without ever taking native ownership.
        if(pendingNative!=true || logical) nativeSide=requireNotNull(pendingNative)
        pendingNative=null; identity=null; target(logical); return true
    }
    private fun notifyLifecycle(intent: Boolean=false) { lifecycle.toList().forEach { it(intent) } }
    private fun basisEdges(value: ExpansionBasis,p: Double)=value.at(boundCurve?.at(p.toFloat())?.toDouble()?:p)
    private fun basisSlope(value: ExpansionBasis,i: Int,p: Double)=value.delta(i)*(boundCurve?.slope(p.toFloat())?.toDouble()?:1.0)
    private var flightSpec=spec; private fun capturedSpec()=contact?.spec?:if(motion.kind==1) flightSpec else spec
    private var contact: Contact?=null; private var lastStamp=clock.stampNow; private var identity: Any?=null; private var disposed by mutableStateOf(false)
    init { clock.checkMutation(); require(spec.band>=MinimumContactBand); motion.onRest={ if(touching && clock.context?.access==MotionAccess.Reduced) endReduced() else applyPendingNoop(); notifyLifecycle() } }
    internal fun updateSpec(value: ExpansionSpec) { clock.checkMutation(); require(value.band>=MinimumContactBand); spec=value }
    private fun context()=requireNotNull(clock.context) { "Publish real EngineContext through U11.00 before expansion intents" }
    private fun guard(stamp: FrameStamp) { clock.checkMutation(); check(!disposed); require(stamp.nanos>=lastStamp.nanos && stamp.nanos>=clock.presentedStamp.nanos) { "Stale expansion input" } }
    private fun endpointSame(old: ExpansionBasis,new: ExpansionBasis)=old.at(if(logical) 1.0 else 0.0).contentEquals(new.at(if(logical) 1.0 else 0.0))
    private fun applyPendingNoop() { val next=pendingBasis; val old=basis; if(!held && !touching && bound==null && motion.settled && next!=null && old!=null && endpointSame(old,next)) { basis=next; pendingBasis=null; identity=null } }
    private fun classify(next: ExpansionBasis,stamp: FrameStamp): BasisChange {
        val old=basis?:return BasisChange.Rescale; val p=motion.rawValue(stamp); val v=motion.rawVelocity(stamp); var c: Double?=null
        for(i in 0..3) { if(old.delta(i)==0.0) { if(next.delta(i)!=0.0) return BasisChange.Rebase } else { val ratio=next.delta(i)/old.delta(i); if(c!=null && ratio!=c) return BasisChange.Rebase; c=ratio } }; if(c!=null && c!=1.0 && v!=0.0) return BasisChange.Rebase
        val physical=bound?.channels; val newEdges=basisEdges(next,p); val oldEdges=basisEdges(old,p); for(i in 0..3) { val x=physical?.get(i)?.rawValue(stamp)?:oldEdges[i]; val w=physical?.get(i)?.rawVelocity(stamp)?:basisSlope(old,i,p)*v; val R=physical?.get(i)?.range?.toDouble()?:max(1.0,abs(old.delta(i))); if(abs(newEdges[i]-x)>1e-8*R || abs(basisSlope(next,i,p)*v-w)>1e-8*R) return BasisChange.Rebase }; return BasisChange.Rescale
    }
    fun bind(rect: MotionRect)=bind(rect,null)
    internal fun bind(rect: MotionRect,geometry: Curve?) { val stamp=clock.stampNow; guard(stamp); require(rect.clock===clock); check(bound==null || bound===rect); if(bound===rect) { require(boundCurve===geometry); return }; check(geometry==null || !touching); val oldCurve=boundCurve; boundCurve=geometry
        val next=pendingBasis?:basis; val prepared=try { next?.let { prepare(logical,stamp,it,rect) }.also { rect.claim(this) } } catch(failure: Throwable) { boundCurve=oldCurve; throw failure }; bound=rect; rect.channels.forEach { it.onRest={ notifyLifecycle() } }; if(prepared!=null) { pendingBasis=null; basis=next; apply(prepared,logical,stamp) } }

    private fun admitDurationBasis(value: ExpansionBasis) {
        value.durationTravelPx?.let { travel ->
            val domain=requireNotNull(clock.spec.geometry) { "Measured duration travel requires the root geometry domain" }
            require(travel<=domain.maxViewportDiagonalPx) { "Duration travel exceeds the admitted viewport" }
        }
    }
    fun setBasis(value: ExpansionBasis): BasisChange = setBasis(value, reanchorAtRest=false)
    /** Sheets follow live layout at rest. Native windows retain their presented-home policy. */
    internal fun setBasis(value: ExpansionBasis, reanchorAtRest: Boolean): BasisChange {
        val stamp = clock.stampNow
        guard(stamp)
        admitDurationBasis(value)
        if (value == basis) { pendingBasis = null; return BasisChange.Rescale }
        val change = classify(value, stamp)
        if (touching || held) { pendingBasis = value; lastStamp = stamp; return change }
        if (basis == null && bound == null) { basis = value; lastStamp = stamp; return change }
        // A layout-only change has no incoming motion to bridge at a resting sheet endpoint.
        // Keep the phase at rest and atomically anchor all physical edges to the new basis.
        val reanchor = reanchorAtRest && basis != null && pendingNative == null && physicalRest &&
            motion.rawValue(stamp) == (if (logical) 1.0 else 0.0)
        if (change == BasisChange.Rebase && bound == null && !reanchor) {
            pendingBasis = value
            applyPendingNoop()
            return change
        }
        val prepared = prepare(logical, stamp, value, bound, reanchor = reanchor)
        basis = value
        pendingBasis = null
        apply(prepared, logical, stamp)
        return change
    }

    /** A new native window has no presented rectangle to preserve. At the ordinary
     * source gate only, seed its first measured home without reusing a dead window's edges. */
    internal fun initializeNativeHome(value: ExpansionBasis, host: ShadowPlane): Boolean {
        val stamp=clock.stampNow; guard(stamp)
        require(host.sameClock(clock)) { "A native host shares its expansion clock" }
        if(held || host.generation!=0L || nativeBoundary!=0f || nativeSide || !physicalRest || motion.rawValue(stamp)!=0.0 || motion.rawVelocity(stamp)!=0.0) return false
        val prepared=prepare(logical,stamp,value,bound,initialize=true)
        basis=value; pendingBasis=null; apply(prepared,logical,stamp)
        return true
    }
    private data class Prepared(val entries: List<Pair<MotionFloat,MotionIntent>>,val plan: EasedPlan?,val duration: Double,val approvedTau: Double,val spec: ExpansionSpec,val gate: Boolean?,val sigma: Double?=null)
    private fun nativeWaiting(q: Boolean)=if(nativeBoundary==null) null else if(awaitingNativeGate || held && pendingNative!=null) pendingNative else q.takeIf { it!=nativeSide }
    /** #854 §1.6: the cross-axis edges that follow the snap phase for [b], by the declared variant or the aspect rule; none without cross travel. */
    private fun snapEdges(law: ResolvedPopupLaw,b: ExpansionBasis): BooleanArray {
        if(cross==null) return BooleanArray(4); val mainX=b.edgeIndex%2==0; val crossEdges=if(mainX) intArrayOf(1,3) else intArrayOf(0,2)
        val snaps=crossEdges.any { b.delta(it)!=0.0 } && when(law.variant) { PopupMotionVariant.CrossAxisSnap -> true
            PopupMotionVariant.Auto -> { val main=if(mainX) b.endBounds.width else b.endBounds.height; val other=if(mainX) b.endBounds.height else b.endBounds.width; main>0f && other/main>law.model.snapAspect }
            else -> false }
        return BooleanArray(4) { snaps && it in crossEdges }
    }
    /** U05 "validate, never clamp": a debug build fails on an unproven extremum; a release build counts it and keeps the motion unchanged. */
    private fun proven(ok: Boolean,what: String) { if(ok) return; if(SpringBandTelemetry.strict) throw IllegalArgumentException("Spring extremum leaves its band: $what"); SpringBandTelemetry.violations++; SpringBandTelemetry.last=what }
    /** #854: every channel is a damped spring from its own analytic state on one [SpringPlan], so value and velocity stay continuous at every intent. */
    private fun prepareSpring(law: ResolvedPopupLaw,q: Boolean,stamp: FrameStamp,next: ExpansionBasis,rect: MotionRect?,initialize: Boolean,reanchor: Boolean): Prepared {
        admitDurationBasis(next)
        val ctx=context(); val display=ctx.displayIntervalSeconds.toDouble(); val x=motion.rawValue(stamp); val v=motion.rawVelocity(stamp); val waiting=nativeWaiting(q)
        val target=waiting?.let { requireNotNull(nativeBoundary).toDouble() }?:if(q) 1.0 else 0.0; val c=cross; val cx=c?.rawValue(stamp)?:x; val cv=c?.rawVelocity(stamp)?:v; val edges=rect?.channels
        val sigma=if(motion.settled && c?.settled!=false && companions.all { it.settled } && edges?.all { it.settled }!=false) context().sigma else flightSigma
        val direction=if(waiting!=null) PopupDirection.Gate else if(q) PopupDirection.Open else PopupDirection.Close; val snap=snapEdges(law,next)
        val mainLaw=law.model.law(law.kind,direction,false); // The cross phase always runs the cross law, so it stays one uniform-law chain whatever the snap of each segment.
        val crossLaw=law.model.law(law.kind,direction,true); val curve=boundCurve?:IdentityCurve
        val residualStates=edges?.let { e -> List(4) { i -> val p=if(snap[i]) cx else x; val pv=if(snap[i]) cv else v; val start=next.at(0.0)[i]; val d=next.delta(i)
            doubleArrayOf(e[i].rawValue(stamp)-start-d*curve.at(p.toFloat()),e[i].rawVelocity(stamp)-d*curve.slope(p.toFloat())*pv) } }
        val rest=x==target && v==0.0 && cx==target && cv==0.0 && (reanchor || residualStates?.all { it[0]==0.0 && it[1]==0.0 }!=false)
        val reduced=ctx.access==MotionAccess.Reduced; val policy=if(reduced) "Reduced" else if(initialize) "Initial" else "Continuous"
        val fluid=law.model.fluid?.takeIf { law.variant==PopupMotionVariant.Fluid }
        if(fluid!=null && !reduced && !initialize) return prepareFluid(fluid,mainLaw,q && waiting==null,target,stamp,next,edges,residualStates,waiting,sigma,law.model.band.toDouble())
        if(reduced || initialize || rest) {
            val entries=mutableListOf(motion to motion.prepareSegment(Rest(target),target.toFloat(),stamp,null,policy)); entries+=companions.mapIndexed { i,m -> val end=companionEnd(i,q && waiting==null); m to m.prepareSegment(Rest(end),end.toFloat(),stamp,null,policy) }; if(c!=null) entries+=c to c.prepareSegment(Rest(target),target.toFloat(),stamp,null,policy)
            if(rect!=null) entries+=rect.channels.mapIndexed { i,m -> val edge=next.at(0.0)[i]+next.delta(i)*curve.at(target.toFloat()); m to m.prepareSegment(Rest(edge),edge.toFloat(),stamp,null,policy) }
            return Prepared(entries,null,0.0,0.0,spec,waiting,sigma)
        }
        val states=mutableListOf(doubleArrayOf(x,v,target,mainLaw.omega/sigma,mainLaw.zeta.toDouble(),1.0)); if(c!=null) states+=doubleArrayOf(cx,cv,target,crossLaw.omega/sigma,crossLaw.zeta.toDouble(),1.0)
        residualStates?.forEachIndexed { i,s -> val l=if(snap[i]) crossLaw else mainLaw; states+=doubleArrayOf(s[0],s[1],0.0,l.omega/sigma,l.zeta.toDouble(),edges!![i].range.toDouble()) }
        val plan=SpringPlan.of(stamp,sigma,display,states); val band=law.model.band.toDouble()
        val phase=plan.segment(x,v,target,mainLaw,1.0,display).also { proven(it.extrema.start>=-band && it.extrema.endInclusive<=1+band,"phase ${it.extrema}") }
        val crossPhase=c?.let { plan.segment(cx,cv,target,crossLaw,1.0,display).also { t -> proven(t.extrema.start>=-band && t.extrema.endInclusive<=1+band || !law.model.admitsCross(c.settled,q),"cross ${t.extrema}") } }
        val entries=mutableListOf(motion to motion.prepareSegment(phase,target.toFloat(),stamp,plan,policy)); if(c!=null) entries+=c to c.prepareSegment(crossPhase!!,target.toFloat(),stamp,plan,policy)
        if(rect!=null) {
            val residuals=List(4) { i -> val s=residualStates!![i]; val room=abs(s[0])+band*edges!![i].range; plan.segment(s[0],s[1],0.0,if(snap[i]) crossLaw else mainLaw,edges[i].range.toDouble(),display).also { t -> proven(t.extrema.start>=-room && t.extrema.endInclusive<=room,"residual $i ${t.extrema}") } }
            entries+=rect.entries(rect.prepareMapped(next,curve,List(4) { if(snap[it]) crossPhase!! else phase },DoubleArray(4) { target },residuals,plan,this))
        }
        return Prepared(entries,null,plan.finish,0.0,spec,waiting,sigma)
    }
    private fun companionEnd(i: Int,open: Boolean)=if(i<4) 0.0 else if(open) cornerRatio.toDouble() else .5
    /** #1083: the phase on [main] and, when the flight turns to [open] or back, that direction's queue from every companion's live state. An intent that keeps
     * the direction leaves the running queue alone. A fixed rectangle rests on its envelope and only a changed envelope moves it, at once while no window shows it. */
    private fun prepareFluid(fluid: FluidMotion,main: SpringLaw,open: Boolean,target: Double,stamp: FrameStamp,next: ExpansionBasis,edges: Array<MotionFloat>?,residuals: List<DoubleArray>?,waiting: Boolean?,sigma: Double,band: Double): Prepared {
        val finish=fluid.finish.toDouble(); val curve=boundCurve?:IdentityCurve; val x=motion.rawValue(stamp); val v=motion.rawVelocity(stamp)
        springExtrema(x,v,target,main.omega/sigma,main.zeta.toDouble()).let { proven(it.start>=-band && it.endInclusive<=1+band,"fluid phase $it") }
        val phase=if(x==target && v==0.0) Rest(target) else FluidSpring(x,v,target,main,sigma,finish)
        val entries=mutableListOf(motion to motion.prepareSegment(phase,target.toFloat(),stamp))
        fun due(delay: Int)=fluid.queueMs((fluid.delaysMs[delay]*fluid.scale*sigma).toFloat())/1000.0
        companions.forEachIndexed { i,m ->
            fun run(to: Double,spring: SpringLaw,delay: Int=-1,end: Double=to,then: SpringLaw=spring) {
                val from=m.rawValue(stamp); val speed=m.rawVelocity(stamp)
                val segment=if(delay<0 && from==to && speed==0.0) Rest(to) else FluidSpring(from,speed,to,spring,sigma,if(i==2) 1.0/next.density else finish,i==2,if(delay<0) Double.POSITIVE_INFINITY else due(delay),end,then)
                entries+=m to m.prepareSegment(segment,end.toFloat(),stamp)
            }
            val end=companionEnd(i,open)
            if(open==opened) { if(m.kind==3 || i==4 && m.target!=end.toFloat()) run(end,main) } else when(i) {
                0 -> run(1.0,fluid.kick,0,0.0,main)
                // Open has no action for kick 1. A Close reversed before its last action leaves it running on to 1, until the next Close clears it.
                1 -> if(!open) run(1.0,main,2,0.0) else if(m.kind==3) run(0.0,main) else if(queuedAt?.let { (stamp.nanos-it.nanos)/1e9/context().durationScale<due(2) }==true) run(1.0,fluid.close)
                2 -> run(fluid.melt.toDouble(),fluid.meltOn,if(open) 3 else 0,0.0,fluid.meltOff)
                3 -> run(1.0,fluid.zoomOut,if(open) 1 else 0,0.0,fluid.zoomIn)
                else -> if(open) run(1.0,main,0,end) else run(end,main)
            }
        }
        val fixed=curve.at(0f)==curve.at(1f)
        edges?.forEachIndexed { i,m -> val s=residuals!![i]; val start=next.at(0.0)[i]; val delta=next.delta(i); val edge=start+delta*curve.at(target.toFloat()); val seat=fixed && !nativeSide
            val still=phase is Rest || fixed || delta==0.0; val segment=if(seat || still && s[0]==0.0 && s[1]==0.0) Rest(edge)
                else MappedEdge(phase,curve,start,delta,FluidSpring(s[0],s[1],0.0,main,sigma,finish*sqrt(m.range.toDouble()),atLeast=if(still) 0.0 else phase.duration))
            entries+=m to m.prepareSegment(segment,edge.toFloat(),stamp,policy=if(seat) "Initial" else "Continuous") }
        return Prepared(entries,null,phase.duration,0.0,spec,waiting,sigma)
    }
    private fun prepare(q: Boolean,stamp: FrameStamp,next: ExpansionBasis,rect: MotionRect?,releaseVelocity: Double?=null,initialize: Boolean=false,reanchor: Boolean=false): Prepared {
        popupLaw?.let { if(contact==null) return prepareSpring(it,q,stamp,next,rect,initialize,reanchor) }
        admitDurationBasis(next)
        val law=contact?.spec?:spec; val ctx=context(); val sigma=ctx.sigma; val x=motion.rawValue(stamp); val v=releaseVelocity?:motion.rawVelocity(stamp); val waiting=nativeWaiting(q); val target=waiting?.let { requireNotNull(nativeBoundary).toDouble() }?:if(q) 1.0 else 0.0; val geometry=contact?.basis?:next; val reference=contact?.reference?:ctx.fullPlayerReferenceTravelPx.toDouble(); val T=if(ctx.access==MotionAccess.Reduced || initialize) 2*ctx.displayIntervalSeconds.toDouble() else expansionDuration(law,(geometry.durationTravelPx?:geometry.edgeTravelPx).toDouble(),reference,x,v,target,sigma,ctx.displayIntervalSeconds.toDouble())
        val edges=rect?.channels; val edgeV=if(releaseVelocity!=null && rect!=null) DoubleArray(4) { (contact?.basis?:basis?:next).delta(it)*releaseVelocity } else null
        require(T.isFinite() && T>0 && T*1e9<=Long.MAX_VALUE.toDouble() && finiteExpansionFinish(law,(geometry.durationTravelPx?:geometry.edgeTravelPx).toDouble()/reference,ctx.displayIntervalSeconds.toDouble())) { "Expansion duration is outside its admitted geometry domain" }; val states=mutableListOf(doubleArrayOf(x,v,target,-law.band.toDouble(),(1f+law.band).toDouble())); if(edges!=null) for(i in 0..3) { val residual=edges[i].rawValue(stamp)-basisEdges(next,x)[i]; val velocity=(edgeV?.get(i)?:edges[i].rawVelocity(stamp))-basisSlope(next,i,x)*v; val room=abs(residual)+law.band*edges[i].range.toDouble(); states.add(doubleArrayOf(residual,velocity,0.0,-room,room)) }
        val rest=x==target && v==0.0 && (reanchor || edges==null || edges.indices.all { edges[it].rawValue(stamp)==basisEdges(next,target)[it] && (edgeV?.get(it)?:edges[it].rawVelocity(stamp))==0.0 }); val reduced=ctx.access==MotionAccess.Reduced; val instant=reduced || initialize
        val plan=if(instant || rest) EasedPlan(stamp,law.core,T,sigma,min(sigma/120,T/4)) else boundedPlan(stamp,law.core,T,sigma,states)
        val policy=if(reduced) "Reduced" else if(initialize) "Initial" else "Continuous"; val segment=if(instant || rest) Rest(target) else plan.segment(x,v,target,states.first()[3]..states.first()[4]); val intents=mutableListOf(motion to motion.prepareSegment(segment,target.toFloat(),stamp,plan,policy,releaseVelocity?.toFloat()))
        if(rect!=null) { val physical=if(instant || rest) rect.channels.mapIndexed { i,m -> m.prepareSegment(Rest(basisEdges(next,target)[i]),basisEdges(next,target)[i].toFloat(),stamp,plan,policy) } else if(boundCurve!=null) rect.prepareMapped(next,requireNotNull(boundCurve),segment,target,plan,this) else rect.prepare(next.rect(target),plan,this,edgeV); intents.addAll(rect.entries(physical)) }; return Prepared(intents,plan,if(instant || rest) 0.0 else T,min(sigma/120,T/4),law,waiting)
    }
    private fun apply(value: Prepared,q: Boolean,stamp: FrameStamp) { value.sigma?.let { flightSigma=it }; if(pendingNative!=value.gate && value.gate!=null) nativeGeneration++; pendingNative=value.gate; (q && value.gate==null).let { if(it!=opened) { opened=it; queuedAt=stamp } }; logical=q; flightSpec=value.spec; lastStamp=stamp; identity=listOf(q,spec,basis,context()); commitAtomic(value.entries); notifyLifecycle(true) }
    fun target(expanded: Boolean,reason: ExpansionReason=ExpansionReason.Programmatic) { val stamp=clock.stampNow; guard(stamp); if(held) { logical=expanded; identity=null; lastStamp=stamp; return }; if(touching) { pendingTarget=expanded; lastStamp=stamp; return }; val current=requireNotNull(basis) { "Measure an expansion basis before target" }; if(identity==listOf(expanded,spec,current,context()) && pendingBasis==null) return; val initialize=reason==ExpansionReason.Restore && !motion.presented && bound?.channels?.any { it.presented }!=true; val prepared=prepare(expanded,stamp,current,bound,initialize=initialize); apply(prepared,expanded,stamp) }
    /** The departing home owns presentation until disposal. Preserve the same phase and edges. */
    internal fun hold() {
        val stamp=clock.stampNow; guard(stamp); check(!touching) { "Contact and departing-home ownership cannot overlap" }
        if(held) return
        // Holding leaves rest too: capture the speed the release will fly at (#854 §1.3).
        if(physicalRest) flightSigma=context().sigma
        val channels=listOfNotNull(motion,cross)+companions+(bound?.channels?.toList()?:emptyList())
        val entries=channels.map { channel ->
            val value=channel.rawValue(stamp)
            channel to channel.prepareSegment(Driven(value,0.0),value.toFloat(),stamp,policy="DrivenInput")
        }
        held=true; identity=null; lastStamp=stamp
        // Frozen destinations also preserve the frame when ordinary live reduction drains these channels.
        queuedAt=null; commitAtomic(entries,true)
        // A held frame is constant: it runs no frames, even while its departing home stays mounted (an offscreen pager page).
        channels.forEach(clock::unregister)
    }
    internal fun release() {
        val stamp=clock.stampNow; guard(stamp)
        if(!held) return
        val next=if(bound!=null) pendingBasis?:basis else basis
        val prepared=requireNotNull(next).let { prepare(logical,stamp,it,bound) }
        held=false
        if(bound!=null) { basis=next; pendingBasis=null }
        apply(prepared,logical,stamp)
    }
    fun contactBegin(stamp: FrameStamp) { guard(stamp); check(!held && !touching); val current=requireNotNull(basis); check(canContact) { "Contact travel cannot normalize the admitted Float tracker domain" }; val p=motion.rawValue(stamp); val sample=bound?.channels?.map { it.rawValue(stamp) }?.toDoubleArray(); val phaseInput=motion.prepareSegment(Driven(p,motion.rawVelocity(stamp)),motion.target,stamp,policy="DrivenInput"); val entries=mutableListOf(motion to phaseInput); bound?.let { r -> val rect=Rect(sample!![0].toFloat(),sample[1].toFloat(),sample[2].toFloat(),sample[3].toFloat()); entries.addAll(r.entries(r.prepareDrive(rect,stamp,this,DoubleArray(4) { r.channels[it].rawVelocity(stamp) }))) }; contact=Contact(current,context().fullPlayerReferenceTravelPx.toDouble(),p,sample,logical,capturedSpec()); touching=true; pendingTarget=null; identity=null; lastStamp=stamp; commitAtomic(entries,true) }
    fun contactMove(edgeDisplacementPx: Float,stamp: FrameStamp) { guard(stamp); check(touching); require(edgeDisplacementPx.isFinite()); val frozen=contact!!; val p=(frozen.p+edgeDisplacementPx/frozen.basis.edgeTravelPx.toDouble()).coerceIn(0.0,1.0); val drive=motion.prepareDrive(p.toFloat(),stamp,if(p==0.0 || p==1.0) 0.0 else null); val entries=mutableListOf(motion to drive); bound?.let { r -> val x=DoubleArray(4) { frozen.edges!![it]+frozen.basis.delta(it)*(p-frozen.p) }; entries.addAll(r.entries(r.prepareDrive(Rect(x[0].toFloat(),x[1].toFloat(),x[2].toFloat(),x[3].toFloat()),stamp,this,DoubleArray(4) { frozen.basis.delta(it)*drive.next.velocity(0.0) }))) }; lastStamp=stamp; commitAtomic(entries,true) }
    fun contactRelease(edgeVelocityPxPerSecond: Float,stamp: FrameStamp): ReleaseDecision { guard(stamp); check(touching); require(edgeVelocityPxPerSecond.isFinite()); val frozen=contact!!; val law=frozen.spec; val v=edgeVelocityPxPerSecond/frozen.basis.edgeTravelPx.toDouble(); require(v.toFloat().isFinite()); val ctx=context(); val sigma=ctx.sigma; val objectTime=max(law.floorMs/1000.0,law.referenceDurationMs/1000.0*((frozen.basis.durationTravelPx?:frozen.basis.edgeTravelPx)/frozen.reference).pow(law.sizeExponent.toDouble())); val referenceVelocity=v*sigma*objectTime/(law.referenceDurationMs/1000.0); val q=if(abs(referenceVelocity)<law.deadBand) motion.rawValue(stamp)>=law.stationaryOpenAt else referenceVelocity>0; return finishContact(q,stamp,v) }
    private fun finishContact(q: Boolean,stamp: FrameStamp,v: Double?): ReleaseDecision { val oldSpec=contact!!.spec; val next=if(bound!=null) pendingBasis?:basis!! else basis!!; val prepared=prepare(q,stamp,next,bound,v); touching=false; contact=null; pendingTarget=null; if(bound!=null) { basis=next; pendingBasis=null }; apply(prepared,q,stamp); if(oldSpec!=spec) identity=null; if(v!=null && prepared.duration>0) clock.events?.let { sink -> clock.observe { sink.releaseBridge(motion,requireNotNull(prepared.plan).tauIn,prepared.approvedTau,context().displayIntervalSeconds.toDouble()) } }; return ReleaseDecision(q,prepared.duration.toFloat(),(v?:motion.rawVelocity(stamp)).toFloat()) }
    fun contactCancel() { val stamp=clock.stampNow; guard(stamp); if(!touching) return; finishContact(pendingTarget?:contact!!.previousTarget,stamp,null) }
    private fun endReduced() { val stamp=clock.stampNow; val next=pendingBasis?:basis; val prepared=next?.let { prepare(logical,stamp,it,bound) }; touching=false; contact=null; pendingTarget=null; if(next!=null) { basis=next; pendingBasis=null }; if(prepared!=null) apply(prepared,logical,stamp) }
    internal fun dispose() { clock.checkMutation(); if(disposed) return; try { check(pendingBasis==null || bound!=null) { "Unbound pending Rebase at owner disposal" } } finally { disposed=true; lifecycle.clear(); motion.onRest=null; motion.dispose(); cross?.let { it.onRest=null; it.dispose() }; companions.forEach { it.onRest=null; it.dispose() }; bound?.dispose() } }
}
/** One expansion owner on the law [law] selects. Popups and presences use the stock law; sheets and the lyrics presence keep their v0.33.21 pace (#846). */
@Composable internal fun rememberExpandCollapse(key: Any,initiallyExpanded: Boolean,law: (UiSpec)->ExpansionSpec): ExpandCollapse { val clock=ownerClock(); val spec=law(LocalUiSpec.current.spec); val owner=remember(clock,key) { ExpandCollapse(clock,spec,initiallyExpanded,key) }; SideEffect { owner.updateSpec(spec) }; DisposableEffect(owner) { onDispose { owner.dispose() } }; return owner }
/** U07.00 (D41–D43): a popup's one expansion, driven only by its components PopupState. The basis (presented home → envelope) comes with the presenter's measurement; an earlier intent waits for it. U04.02a: retained faces (MorphFaces, presence, panel) start the same owner at [initial]. */
@Stable internal class PopupMotion(private val clock: UiClock,spec: ExpansionSpec,key: Any,initial: Boolean=false,kind: PopupKind=PopupKind.Legacy) { internal val expansion=ExpandCollapse(clock,spec,initial,key to "popup").also { it.usePopupLaw(clock.spec.popupMotion,kind) }; private var placed=false; private var shown=initial
    internal var bounds by mutableStateOf<MotionRect?>(null); private set
    internal fun show(visible: Boolean) { clock.checkMutation(); if(placed) expansion.target(visible); shown=visible }
    internal fun place(basis: ExpansionBasis) {
        expansion.setBasis(basis)
        if(!placed) {
            val span=requireNotNull(clock.spec.geometry).maxViewportDiagonalPx
            val rect=MotionRect(clock,if(expansion.expanded) basis.endBounds else basis.startBounds,EdgeRanges(span,span,span,span),expansion)
            expansion.bind(rect); bounds=rect
        }
        placed=true; expansion.target(shown)
    } }
/** [kind] selects the #854 spring model; [PopupKind.Legacy] runs [law]: the v0.33.21 popup spring for popups and presences, the
 * selection panel its own (#869). */
@Composable internal fun rememberPopupMotion(key: Any,initial: Boolean=false,kind: PopupKind=PopupKind.Legacy,law: (UiSpec)->ExpansionSpec={ it.expansion }): PopupMotion { val clock=ownerClock(); val spec=law(LocalUiSpec.current.spec); val owner=remember(clock,key,kind) { PopupMotion(clock,spec,key,initial,kind) }; SideEffect { owner.expansion.updateSpec(spec) }; DisposableEffect(owner) { onDispose { owner.expansion.dispose() } }; return owner }
