-- Mueve en este cliente, de forma suave, lo que el servidor publica con atributos "Movil...":
--  · la autocaravana durante el viaje (posición + velocidad, con predicción)
--  · los coches de la carretera (posición inicial + velocidad constante)
local RunService = game:GetService("RunService")

local Movimiento = {}

local autos: { [Model]: { cf: CFrame? } } = {}
local coches: { [BasePart]: boolean } = {}

local function registrar(obj: Instance)
	if obj:IsA("Model") and obj.Name == "Autocaravana" then
		autos[obj] = { cf = nil }
	elseif obj:IsA("BasePart") and obj.Name == "Coche" then
		coches[obj] = true
	end
end

function Movimiento.iniciar()
	for _, obj in workspace:GetDescendants() do
		registrar(obj)
	end
	workspace.DescendantAdded:Connect(registrar)
	workspace.DescendantRemoving:Connect(function(obj)
		autos[obj :: any] = nil
		coches[obj :: any] = nil
	end)

	RunService.RenderStepped:Connect(function(dt)
		local ahora = workspace:GetServerTimeNow()
		for modelo, estado in autos do
			if modelo:GetAttribute("MovilActivo") ~= true then
				estado.cf = nil
				continue
			end
			local origen = modelo:GetAttribute("MovilOrigen")
			local x = modelo:GetAttribute("MovilX")
			local z = modelo:GetAttribute("MovilZ")
			if typeof(origen) ~= "Vector3" or type(x) ~= "number" or type(z) ~= "number" then
				continue
			end
			local giro = modelo:GetAttribute("MovilGiro") or 0
			local velocidad = modelo:GetAttribute("MovilVelocidad") or 0
			-- Un poquito por delante para compensar el retraso de la red.
			local objetivo = CFrame.new(origen + Vector3.new(x, 0, z + velocidad * 0.08)) * CFrame.Angles(0, giro, 0)
			if not estado.cf or (estado.cf.Position - objetivo.Position).Magnitude > 40 then
				estado.cf = objetivo
			else
				estado.cf = (estado.cf :: CFrame):Lerp(objetivo, 1 - math.exp(-dt * 12))
			end
			modelo:PivotTo(estado.cf :: CFrame)
		end
		for coche in coches do
			local base = coche:GetAttribute("MovilBase")
			local velocidad = coche:GetAttribute("MovilVelocidad")
			local inicio = coche:GetAttribute("MovilInicio")
			if typeof(base) == "Vector3" and type(velocidad) == "number" and type(inicio) == "number" then
				coche.CFrame = CFrame.new(base + Vector3.new(0, 0, velocidad * (ahora - inicio)))
			end
		end
	end)
end

return Movimiento
