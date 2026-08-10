public Collection<Skill> getAllSkills()
{
	return java.util.Collections.unmodifiableCollection(_skillsByHash.values());
}
