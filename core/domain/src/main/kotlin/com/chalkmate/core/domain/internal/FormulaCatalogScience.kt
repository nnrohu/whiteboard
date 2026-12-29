package com.chalkmate.core.domain.internal

import com.chalkmate.core.domain.api.FormulaCard
import com.chalkmate.core.domain.api.FormulaSubject.CHEMISTRY
import com.chalkmate.core.domain.api.FormulaSubject.PHYSICS

private fun phys(id: String, topic: String, title: String, latex: String): FormulaCard =
    FormulaCard(id, PHYSICS, topic, title, latex)

private fun chem(id: String, topic: String, title: String, latex: String): FormulaCard =
    FormulaCard(id, CHEMISTRY, topic, title, latex)

internal val physicsFormulaCards: List<FormulaCard> = listOf(
    // Mechanics (14)
    phys("p_vel", "Mechanics", "Average velocity", """v = \frac{\Delta x}{\Delta t}"""),
    phys("p_acc", "Mechanics", "Acceleration", """a = \frac{v - u}{t}"""),
    phys("p_kin1", "Mechanics", "Velocity-time relation", """v = u + at"""),
    phys("p_kin2", "Mechanics", "Position-time relation", """s = ut + \frac{1}{2}at^2"""),
    phys("p_kin3", "Mechanics", "Velocity-position relation", """v^2 = u^2 + 2as"""),
    phys("p_new2", "Mechanics", "Newton's second law", """F = ma"""),
    phys("p_mom", "Mechanics", "Linear momentum", """p = mv"""),
    phys("p_imp", "Mechanics", "Impulse", """J = F\Delta t = \Delta p"""),
    phys("p_work", "Mechanics", "Work done", """W = Fd\cos\theta"""),
    phys("p_ke", "Mechanics", "Kinetic energy", """K = \frac{1}{2}mv^2"""),
    phys("p_pe", "Mechanics", "Gravitational potential energy", """U = mgh"""),
    phys("p_pow", "Mechanics", "Mechanical power", """P = \frac{W}{t} = Fv"""),
    phys("p_grav", "Mechanics", "Universal gravitation", """F = G\frac{m_1 m_2}{r^2}"""),
    phys("p_cent", "Mechanics", "Centripetal acceleration", """a_c = \frac{v^2}{r}"""),
    // Electricity & Magnetism (8)
    phys("p_ohm", "Electricity", "Ohm's law", """V = IR"""),
    phys("p_epow", "Electricity", "Electrical power", """P = VI = I^2R = \frac{V^2}{R}"""),
    phys("p_rser", "Electricity", "Resistors in series", """R_s = R_1 + R_2 + \cdots"""),
    phys("p_rpar", "Electricity", "Resistors in parallel", """\frac{1}{R_p} = \frac{1}{R_1} + \frac{1}{R_2}"""),
    phys("p_coul", "Electricity", "Coulomb's law", """F = k\frac{|q_1 q_2|}{r^2}"""),
    phys("p_cap", "Electricity", "Capacitance", """C = \frac{Q}{V}"""),
    phys("p_ceng", "Electricity", "Capacitor energy", """U = \frac{1}{2}CV^2"""),
    phys("p_far", "Magnetism", "Faraday's law", """\varepsilon = -N\frac{\Delta\Phi_B}{\Delta t}"""),
    // Waves & Optics (6)
    phys("p_wave", "Waves", "Wave speed", """v = f\lambda"""),
    phys("p_freq", "Waves", "Frequency and period", """f = \frac{1}{T}"""),
    phys("p_snell", "Optics", "Snell's law", """n_1\sin\theta_1 = n_2\sin\theta_2"""),
    phys("p_lens", "Optics", "Thin lens equation", """\frac{1}{f} = \frac{1}{v} - \frac{1}{u}"""),
    phys("p_mirror", "Optics", "Mirror equation", """\frac{1}{f} = \frac{1}{v} + \frac{1}{u}"""),
    phys("p_mag", "Optics", "Magnification", """m = \frac{h_i}{h_o}"""),
    // Thermodynamics & Modern (5)
    phys("p_heat", "Thermo", "Specific heat", """Q = mc\Delta T"""),
    phys("p_lat", "Thermo", "Latent heat", """Q = mL"""),
    phys("p_eff", "Thermo", "Carnot efficiency", """\eta = 1 - \frac{T_C}{T_H}"""),
    phys("p_press", "Fluids", "Hydrostatic pressure", """P = P_0 + \rho gh"""),
    phys("p_mass_e", "Modern", "Mass-energy equivalence", """E = mc^2"""),
)

internal val chemistryFormulaCards: List<FormulaCard> = listOf(
    // Stoichiometry & Solutions (9)
    chem("c_mol", "Stoichiometry", "Number of moles", """n = \frac{m}{M}"""),
    chem("c_avo", "Stoichiometry", "Particles from moles", """N = nN_A"""),
    chem("c_dens", "Matter", "Density", """\rho = \frac{m}{V}"""),
    chem("c_molar", "Solutions", "Molarity", """M = \frac{n}{V}"""),
    chem("c_molal", "Solutions", "Molality", """m = \frac{n_{\text{solute}}}{m_{\text{solvent (kg)}}}"""),
    chem("c_dil", "Solutions", "Dilution law", """M_1 V_1 = M_2 V_2"""),
    chem(
        "c_mass_pct",
        "Solutions",
        "Mass percent",
        """\% = \frac{m_{\text{solute}}}{m_{\text{solution}}} \times 100""",
    ),
    chem(
        "c_yield",
        "Stoichiometry",
        "Percent yield",
        """\%Y = \frac{Y_{\text{actual}}}{Y_{\text{theoretical}}} \times 100""",
    ),
    chem("c_osm", "Solutions", "Osmotic pressure", """\Pi = iMRT"""),
    // Gas Laws (6)
    chem("c_boyle", "Gases", "Boyle's law", """P_1 V_1 = P_2 V_2"""),
    chem("c_charles", "Gases", "Charles's law", """\frac{V_1}{T_1} = \frac{V_2}{T_2}"""),
    chem("c_gay", "Gases", "Gay-Lussac's law", """\frac{P_1}{T_1} = \frac{P_2}{T_2}"""),
    chem("c_comb", "Gases", "Combined gas law", """\frac{P_1 V_1}{T_1} = \frac{P_2 V_2}{T_2}"""),
    chem("c_ideal", "Gases", "Ideal gas law", """PV = nRT"""),
    chem("c_dalton", "Gases", "Dalton's partial pressures", """P_{\text{total}} = P_1 + P_2 + \cdots"""),
    // Acids, Bases & Equilibrium (7)
    chem("c_ph", "Acids/Bases", "pH definition", """\text{pH} = -\log[H^+]"""),
    chem("c_poh", "Acids/Bases", "pOH definition", """\text{pOH} = -\log[OH^-]"""),
    chem("c_ph_poh", "Acids/Bases", "pH + pOH at 25°C", """\text{pH} + \text{pOH} = 14"""),
    chem("c_kw", "Equilibrium", "Water ionic product", """K_w = [H^+][OH^-] = 10^{-14}"""),
    chem("c_hh", "Acids/Bases", "Henderson-Hasselbalch", """\text{pH} = \text{p}K_a + \log\frac{[A^-]}{[HA]}"""),
    chem("c_gibbs", "Thermo", "Gibbs free energy", """\Delta G = \Delta H - T\Delta S"""),
    chem("c_kp_kc", "Equilibrium", "Kp and Kc relation", """K_p = K_c(RT)^{\Delta n}"""),
    // Kinetics & Atomic (8)
    chem("c_arrh", "Kinetics", "Arrhenius equation", """k = Ae^{-E_a / (RT)}"""),
    chem("c_half1", "Kinetics", "First-order half-life", """t_{1/2} = \frac{\ln 2}{k}"""),
    chem("c_nernst", "Electrochem", "Nernst equation", """E = E^\circ - \frac{RT}{nF}\ln Q"""),
    chem("c_farad", "Electrochem", "Faraday electrolysis", """m = \frac{ItM}{nF}"""),
    chem("c_planck", "Atomic", "Photon energy", """E = hf = \frac{hc}{\lambda}"""),
    chem("c_debrog", "Atomic", "de Broglie wavelength", """\lambda = \frac{h}{mv}"""),
    chem("c_bohr", "Atomic", "Hydrogen energy levels", """E_n = -\frac{13.6\text{ eV}}{n^2}"""),
    chem("c_raoult", "Solutions", "Raoult's law", """P_A = X_A P_A^\circ"""),
)
