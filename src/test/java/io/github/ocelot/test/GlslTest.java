package io.github.ocelot.test;

import io.github.ocelot.glslprocessor.api.GlslParser;
import io.github.ocelot.glslprocessor.api.GlslSyntaxException;
import io.github.ocelot.glslprocessor.api.grammar.GlslVersionStatement;
import io.github.ocelot.glslprocessor.api.node.GlslNode;
import io.github.ocelot.glslprocessor.api.node.GlslTree;
import io.github.ocelot.glslprocessor.api.node.function.GlslFunctionNode;
import io.github.ocelot.glslprocessor.api.visitor.GlslTreeStringWriter;
import io.github.ocelot.glslprocessor.lib.anarres.cpp.LexerException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static io.github.ocelot.test.GlslTestHelper.testSpeed;

public class GlslTest {

    @Test
    void testParser() throws GlslSyntaxException {
        GlslTree tree = GlslParser.parse("#version 330 core\nfloat a = 1.0 + 3.0;");
        Assertions.assertEquals(new GlslVersionStatement(330, true), tree.getVersionStatement());

        GlslNode replace = GlslParser.parseExpression("2 + 7 / 3 + max(gl_Position.x, 2.0);");

        tree.fields().forEach(node -> node.setInitializer(replace));

        GlslTreeStringWriter stringWriter = new GlslTreeStringWriter();
        tree.visit(stringWriter);

        System.out.println(stringWriter);
    }

    @Test
    void testSet() throws GlslSyntaxException {
        testSpeed("""
                #version 330 core
                
                uniform vec4 color;
                
                void main() {
                    highp float test;
                    test = 2.0;
                }
                """);
    }

    @Test
    void testCall() throws GlslSyntaxException {
        testSpeed("""
                void main() {
                    vec4 baseColor = texture(DiffuseSampler0, texCoord);
                }
                """);
    }

    @Test
    void testShader() throws GlslSyntaxException {
        testSpeed("""
                #version 430 core
                
                uniform sampler2D DiffuseSampler0;
                uniform sampler2D DiffuseDepthSampler;
                
                const float FogStart = 0;
                const float FogEnd = 100;
                uniform vec4 FogColor;
                uniform int FogShape;
                
                in vec2 texCoord;
                
                out vec4 fragColor;
                
                vec3 test(int) {
                    return normalize(vec3(7.0, 0.0, 1.0));
                }
                
                void main() {
                    vec4 baseColor = texture(DiffuseSampler0, texCoord);
                    float depthSample = texture(DiffuseDepthSampler, texCoord).r;
                    vec3 pos = viewPosFromDepthSample(depthSample, texCoord);
                
                    {
                        int a = 4;
                        float b = 7.0;
                        {
                            float h = 7.0;
                            int w = 1;
                        }
                    }
                
                    for (int i = 0; i < 7; i++) {
                        float g = float(i);
                        int k = 1;
                    }
                
                    float vertexDistance = fog_distance(pos, FogShape);
                    fragColor = linear_fog(baseColor, vertexDistance, FogStart, FogEnd, FogColor);
                }
                """);
    }

    @Test
    void testReturn() throws GlslSyntaxException {
        testSpeed("""
                #version 430 core
                
                vec3 test(inout vec3 test, int) {
                    return normalize(vec3(7.0, 0.0, 1.0));
                }
                """);
    }

    @Test
    void testCompute() throws GlslSyntaxException {
        testSpeed("""
                #version 430 core
                
                #extension GL_ARB_compute_shader : enable
                #extension GL_ARB_shader_atomic_counters : enable
                #extension GL_ARB_shader_storage_buffer_object : enable
                
                layout(std140) uniform CameraMatrices {
                    mat4 ProjMat;
                    mat4 IProjMat;
                    mat4 ViewMat;
                    mat4 IViewMat;
                    mat3 IViewRotMat;
                    vec3 CameraPosition;
                    float NearPlane;
                    float FarPlane;
                } VeilCamera;
                
                layout(std430) readonly buffer VeilLightInstanced {
                    float data[];
                };
                
                layout(std430) writeonly buffer VeilLightIndirect {
                    int commands[];
                };
                
                layout(binding = 0) uniform atomic_uint VeilLightCount;
                
                uniform int HighResSize;
                uniform int LowResSize;
                uniform int LightSize;
                uniform int PositionOffset;
                uniform int RangeOffset;
                uniform float FrustumPlanes[24];
                
                bool testSphere(float x, float y, float z, float r) {
                    return FrustumPlanes[0] * x + FrustumPlanes[1] * y + FrustumPlanes[2] * z + FrustumPlanes[3] >= -r &&
                           FrustumPlanes[4] * x + FrustumPlanes[5] * y + FrustumPlanes[6] * z + FrustumPlanes[7] >= -r &&
                           FrustumPlanes[8] * x + FrustumPlanes[9] * y + FrustumPlanes[10] * z + FrustumPlanes[11] >= -r &&
                           FrustumPlanes[12] * x + FrustumPlanes[13] * y + FrustumPlanes[14] * z + FrustumPlanes[15] >= -r &&
                           FrustumPlanes[16] * x + FrustumPlanes[17] * y + FrustumPlanes[18] * z + FrustumPlanes[19] >= -r &&
                           FrustumPlanes[20] * x + FrustumPlanes[21] * y + FrustumPlanes[22] * z + FrustumPlanes[23] >= -r;
                }
                
                layout (local_size_x = 1, local_size_y = 1, local_size_z = 1) in;
                void main() {
                    uint lightId = gl_GlobalInvocationID.x;
                    uint lightDataIndex = lightId * LightSize;
                
                    float x = data[lightDataIndex + PositionOffset];
                    float y = data[lightDataIndex + PositionOffset + 1];
                    float z = data[lightDataIndex + PositionOffset + 2];
                    float range = data[lightDataIndex + RangeOffset];
                    float dx = x - VeilCamera.CameraPosition.x;
                    float dy = y - VeilCamera.CameraPosition.y;
                    float dz = z - VeilCamera.CameraPosition.z;
                
                    bool visible = testSphere(dx, dy, dz, range * 1.414);
                    if (visible) {
                        uint i = atomicCounterIncrement(
                        /*#test*/
                        VeilLightCount
                        ) * 5;
                        bool highRes = dx * dx + dy * dy + dz * dz <= range * range;
                        commands[i] = highRes ? HighResSize : LowResSize;
                        commands[i + 1] = 1;
                        commands[i + 2] = !highRes ? HighResSize : 0;
                        commands[i + 3] = 0;
                        commands[i + 4] = int(lightId);
                    }
                }""");
    }

    @Test
    void testArray() throws GlslSyntaxException {
        GlslTree tree = testSpeed("""
                // #test
                void main() {
                    // test not going to be detected
                    // #slider 1    2 3    4
                    // test
                    // #cheezzit
                    float fragmentDistance = -ProjMat[3].z / ((gl_FragCoord.z) * -2.0 + 1.0 - ProjMat[2].z);
                }
                """);

        for (Map.Entry<String, GlslNode> entry : tree.getMarkers().entrySet()) {
            System.out.println(entry.getKey() + ": " + entry.getValue().toSourceString());
        }
    }

    @Test
    void testPrimitiveArray() throws GlslSyntaxException {
        testSpeed("""
                #version 150
                
                const vec3[] COLORS = vec3[](
                    vec3(0.022087, 0.098399, 0.110818),
                    vec3(0.011892, 0.095924, 0.089485),
                    vec3(0.027636, 0.101689, 0.100326),
                    vec3(0.046564, 0.109883, 0.114838),
                    vec3(0.064901, 0.117696, 0.097189),
                    vec3(0.063761, 0.086895, 0.123646),
                    vec3(0.084817, 0.111994, 0.166380),
                    vec3(0.097489, 0.154120, 0.091064),
                    vec3(0.106152, 0.131144, 0.195191),
                    vec3(0.097721, 0.110188, 0.187229),
                    vec3(0.133516, 0.138278, 0.148582),
                    vec3(0.070006, 0.243332, 0.235792),
                    vec3(0.196766, 0.142899, 0.214696),
                    vec3(0.047281, 0.315338, 0.321970),
                    vec3(0.204675, 0.390010, 0.302066),
                    vec3(0.080955, 0.314821, 0.661491)
                );
                
                const mat4 SCALE_TRANSLATE = mat4(
                    0.5, 0.0, 0.0, 0.25,
                    0.0, 0.5, 0.0, 0.25,
                    0.0, 0.0, 1.0, 0.0,
                    0.0, 0.0, 0.0, 1.0
                );
                """);
    }

    @Test
    void testSmall() throws GlslSyntaxException {
        GlslTree tree = testSpeed("void mainImage(out vec4 z,vec2 I){z*=0.;for(vec3 R=iResolution;dot(z,z)<9.;z.z+=.1)z.xy=vec2(z.x*z.x-z.y*z.y,2.*z.x*z.y)+2.*(I+I-R.xy)/R.x;}");

        GlslFunctionNode mainImage = tree.functions().filter(fun -> fun.getHeader().getName().equals("mainImage")).findFirst().orElseThrow();
        Assertions.assertNotNull(mainImage.getBody());
        mainImage.getBody().addAll(GlslParser.parseExpressionList("return 42;"));

        GlslTreeStringWriter writer = new GlslTreeStringWriter();
        tree.visit(writer);
        System.out.println(writer);
    }

    @Test
    void testStruct() throws GlslSyntaxException {
        GlslTree tree = testSpeed("""
                out vec4 fragColor;
                
                flat struct AreaLightResult { vec3 position; float angle; };
                AreaLightResult closestPointOnPlaneAndAngle(vec3 point, mat4 planeMatrix, vec2 planeSize) {
                    return AreaLightResult((inverse(planeMatrix) * vec4(localSpacePointOnPlane, 1.0)).xyz, angle);
                }
                
                void main() {
                    AreaLightResult areaLightInfo = closestPointOnPlaneAndAngle(pos, lightMat, size);
                }
                """);
        Assertions.assertDoesNotThrow(tree::toSourceString);
    }

    @Test
    void testWeird() throws GlslSyntaxException {
        testSpeed("""
                void main() {
                    int m0=x%2,m=m0+1;
                }
                """);
    }

    @Test
    void testMatrix() throws GlslSyntaxException {
        testSpeed("""
                void main() {
                    if (ProjMat[2][3] != 0.) {
                        shadeColor = vec4(0.);
                        vertexColor = vec4(-1.);
                        lightMapColor = vec4(1.);
                    }
                }
                """);
    }

    @Test
    void testPreprocessor() throws GlslSyntaxException, LexerException {
        Map<String, String> macros = new HashMap<>();
        GlslTree tree = GlslParser.preprocessParse("""
                #version 110 compatibility
                
                #ifdef GL_compatibility_profile
                const int a = 4;
                #endif
                
                void main() {
                    if (ProjMat[2][3] != 0.) {
                        shadeColor = vec4(0.);
                        vertexColor = vec4(-1.);
                        lightMapColor = vec4(1.);
                    }
                }
                """, macros);

        GlslTreeStringWriter writer = new GlslTreeStringWriter();
        tree.visit(writer);
        System.out.println(writer);
    }

    @Test
    void testMatrix2() throws GlslSyntaxException {
        testSpeed("""
                void main() {
                    vec3 size = Position * Distance;
                    size.x *= length(VeilCamera.ViewMat[0].xyz);// Basis vector X
                    size.y *= length(VeilCamera.ViewMat[1].xyz);// Basis vector Y
                    size.z *= length(VeilCamera.ViewMat[2].xyz);// Basis vector Z
                }
                """);
    }

    @Test
    void testMethodMatrix() throws GlslSyntaxException {
        testSpeed("""
                #version 150
                
                uniform sampler2D Sampler0;
                uniform sampler2D Sampler2;
                uniform sampler2D DiffuseDepthSampler;
                
                uniform mat4 ProjMat;
                uniform vec4 ColorModulator;
                uniform float FogStart;
                uniform float FogEnd;
                uniform vec4 FogColor;
                uniform vec2 ScreenSize;
                
                in float vertexDistance;
                in vec2 texCoord0;
                in vec4 vertexColor;
                
                out vec4 fragColor;
                
                float linearizeDepth(float depthSample) {
                    // Same calculation mojang does, to linearize depths using the projection matrix values
                    return -ProjMat[3].z / (depthSample * -2.0 + 1.0 - ProjMat[2].z);
                }
                
                void main() {
                    vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
                    if (color.a < 0.001) {
                        discard;
                    }
                
                    // Depth only occupies the red channel, we don't care about the other two
                    float depthSample = texture(DiffuseDepthSampler, gl_FragCoord.xy / ScreenSize).r;
                
                    float depth = linearizeDepth(depthSample);
                    float particleDepth = linearizeDepth(gl_FragCoord.z);
                
                    // Linearly blends from 1x to 0x opacity at 1+ meter depth difference to 0 depth difference
                    float opacity = color.a * min(depth - particleDepth, 1.0);
                
                    fragColor = linear_fog(vec4(color.rgb, opacity), vertexDistance, FogStart, FogEnd, FogColor);
                }
                """);
    }

    @Test
    void testFor() throws GlslSyntaxException {
        testSpeed("""
                void main() {
                    for (int i = 0; i < EndPortalLayers; i++) {
                	    color += (textureProj(Sampler1, (texProj0 * end_portal_layer(float((i + 1))))).rgb * COLORS[i]);
                    }
                }""");
    }

    @Test
    void testSwitch() throws GlslSyntaxException {
        testSpeed("""
                void main() {
                    int a = 1;
                    switch(a) {
                        case 1:
                            break;
                        case 2:
                            continue;
                    }
                }""");
    }

    @Test
    void testMul() throws GlslSyntaxException {
        testSpeed("""
                void main() {
                    vec3 a = texture(Sampler0,texCoord0) * vec3(1,0,1);
                }""");
    }

    @Test
    void testArraySemicolon() throws GlslSyntaxException {
        testSpeed("""
                layout(binding = 1) readonly buffer shadowData {
                    vec2 shadowViewBoundsMin;
                    vec2 shadowViewBoundsMax;
                    vec2 pcfDiskOffset[max(6, 4)];
                    vec2 pcssDiskOffset[max(6, 4)];
                };""");
    }

    @Test
    void testFunctionPrototype() throws GlslSyntaxException {
        GlslTree tree = GlslParser.parse("""
        void prototype(int a);

        void main() {
            prototype(5);
        }
        """);
        System.out.println(tree.toSourceString());
    }

    @Test
    void testWeirdConditional() throws GlslSyntaxException {
        GlslTree tree = GlslParser.parse("""
        void main() {
            bool b = true;
            b ? gl_FragColor = vec4(1.0) : gl_FragColor = vec4(0.0);
            int a = b ? 4 : 2;
        }
        """);
        System.out.println(tree.toSourceString());
    }

    @Test
    void testPrecision() throws GlslSyntaxException {
        GlslTree tree = GlslParser.parse("""
        #version 330 core
        // Precision qualifiers are allowed but ignored on desktop GLSL
        precision mediump float;
        void main() {
        }
        """);
        System.out.println(tree.toSourceString());
    }

    @Test
    void testVarying() throws GlslSyntaxException {
        GlslTree tree = GlslParser.parse("""
        varying float test;

        void main() {
            test = 5.0;
        }
        """);
        System.out.println(tree.toSourceString());
    }

    @Test
    void testConditional() throws GlslSyntaxException {
        GlslTree tree = GlslParser.parse("""
        void main() {
            bool flag = true;
            int a = 5 * (flag ? 2 : 3);
        }
        """);
        System.out.println(tree.toSourceString());
    }

    @Test
    void testIncrement() throws GlslSyntaxException {
        GlslTree tree = GlslParser.parse("""
        void main() {
            gl_FragColor = vec4(1.0);
            i++;
            gl_FragColor = vec4(0.0);
        }
        """);
        System.out.println(tree.toSourceString());
    }

    @Test
    void testA() throws GlslSyntaxException {
        GlslTree tree = GlslParser.parse("""
        void main() {
            float t = -(-b - sqrt(disc));
        }
        """);
        System.out.println(tree.toSourceString());
    }

    @Test
    void testEvilTernary() throws GlslSyntaxException {
        GlslTree tree = GlslParser.parse("""
        out vec4 fragColor;
        
        void main() {
            bool flag = true;
            if((true ? (5 * ((flag = false) ? 2 : 3) > 2) : true) == false) {
                fragColor = vec4(0.0, 0.8, 0.0, 1.0);
            } else {
                fragColor = vec4(0.9, 0.0, 0.0, 1.0);
            }
        }
        """);
        System.out.println(tree.toSourceString());
    }
}
