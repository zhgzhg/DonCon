package com.github.zhgzhg.doncon.launch;

import com.github.zhgzhg.doncon.DonCon;

/**
 * The IDE silently skips a tool without a class named exactly as its folder, letter case included. Thanks to this one
 * tools/doncon works as well as tools/DonCon. It's in another package because Windows can't have both files in one folder.
 */
public final class doncon extends DonCon {}
